//! Rust-owned GLES2 mesh pipeline using Minecraft's block atlas and live 16x16 lightmap.
//! Vertex color carries vanilla tint, directional face shade and ambient occlusion; UV2 samples
//! the lightmap containing dimension ambient light, sky/block light, gamma and vision effects.
//! Vertex layout: position.xyz + color.rgba + atlas.uv + block/sky light (11 f32 values per vertex).
use std::ffi::{c_void, CStr, CString};
use std::os::raw::{c_char, c_int, c_uchar};
use std::ptr;
use std::sync::{Mutex, atomic::{AtomicU32, Ordering}};

const VERTEX_SHADER: u32 = 0x8B31;
const FRAGMENT_SHADER: u32 = 0x8B30;
const COMPILE_STATUS: u32 = 0x8B81;
const LINK_STATUS: u32 = 0x8B82;
const INFO_LOG_LENGTH: u32 = 0x8B84;
const ARRAY_BUFFER: u32 = 0x8892;
const ARRAY_BUFFER_BINDING: u32 = 0x8894;
const DYNAMIC_DRAW: u32 = 0x88E8;
const FLOAT: u32 = 0x1406;
const TRIANGLES: u32 = 0x0004;
const CURRENT_PROGRAM: u32 = 0x8B8D;
const ATTRIB_ENABLED: u32 = 0x8622;
const ATTRIB_SIZE: u32 = 0x8623;
const ATTRIB_STRIDE: u32 = 0x8624;
const ATTRIB_TYPE: u32 = 0x8625;
const ATTRIB_NORMALIZED: u32 = 0x886A;
const ATTRIB_BUFFER: u32 = 0x889F;
const ATTRIB_POINTER: u32 = 0x8645;
const DEPTH_TEST: u32 = 0x0B71;
const DEPTH_FUNC: u32 = 0x0B74;
const DEPTH_WRITEMASK: u32 = 0x0B72;
const LEQUAL: u32 = 0x0203;
const BLEND: u32 = 0x0BE2;
const BLEND_SRC_RGB: u32 = 0x80C9;
const BLEND_DST_RGB: u32 = 0x80C8;
const SRC_ALPHA: u32 = 0x0302;
const ONE_MINUS_SRC_ALPHA: u32 = 0x0303;
const TEXTURE_2D: u32 = 0x0DE1;
const TEXTURE0: u32 = 0x84C0;
const TEXTURE1: u32 = 0x84C1;
const ACTIVE_TEXTURE: u32 = 0x84E0;
const TEXTURE_BINDING_2D: u32 = 0x8069;
static ATLAS_TEXTURE: AtomicU32 = AtomicU32::new(0);
static LIGHTMAP_TEXTURE: AtomicU32 = AtomicU32::new(0);

pub fn set_textures(atlas: u32, lightmap: u32) {
    ATLAS_TEXTURE.store(atlas, Ordering::Relaxed);
    LIGHTMAP_TEXTURE.store(lightmap, Ordering::Relaxed);
}

#[link(name = "GLESv2")]
unsafe extern "C" {
    fn glCreateShader(kind:u32)->u32; fn glShaderSource(s:u32,c:c_int,src:*const *const c_char,len:*const c_int);
    fn glCompileShader(s:u32); fn glGetShaderiv(s:u32,p:u32,v:*mut c_int);
    fn glGetShaderInfoLog(s:u32,m:c_int,l:*mut c_int,o:*mut c_char); fn glDeleteShader(s:u32);
    fn glCreateProgram()->u32; fn glAttachShader(p:u32,s:u32); fn glLinkProgram(p:u32);
    fn glGetProgramiv(p:u32,n:u32,v:*mut c_int); fn glGetProgramInfoLog(p:u32,m:c_int,l:*mut c_int,o:*mut c_char);
    fn glDeleteProgram(p:u32); fn glUseProgram(p:u32); fn glGetAttribLocation(p:u32,n:*const c_char)->c_int; fn glGetUniformLocation(p:u32,n:*const c_char)->c_int; fn glUniform1i(location:c_int,value:c_int);
    fn glGenBuffers(n:c_int,b:*mut u32); fn glBindBuffer(t:u32,b:u32);
    fn glBufferData(t:u32,size:isize,data:*const c_void,usage:u32);
    fn glGetIntegerv(n:u32,v:*mut c_int); fn glGetVertexAttribiv(i:u32,n:u32,v:*mut c_int);
    fn glGetVertexAttribPointerv(i:u32,n:u32,p:*mut *mut c_void);
    fn glEnableVertexAttribArray(i:u32); fn glDisableVertexAttribArray(i:u32);
    fn glVertexAttribPointer(i:u32,size:c_int,t:u32,n:u8,stride:c_int,p:*const c_void);
    fn glDrawArrays(mode:u32,first:c_int,count:c_int);
    fn glIsEnabled(cap:u32)->u8; fn glEnable(cap:u32); fn glDisable(cap:u32);
    fn glDepthFunc(func:u32); fn glDepthMask(flag:u8); fn glGetBooleanv(pname:u32,data:*mut u8);
    fn glActiveTexture(texture:u32); fn glBindTexture(target:u32,texture:u32);
    fn glBlendFunc(source:u32,destination:u32);
}

struct Pipeline { program:u32, buffer:u32, position:u32, color:u32, uv:u32, light:u32, sampler:c_int, lightmap_sampler:c_int }
static PIPELINE: Mutex<Option<Pipeline>> = Mutex::new(None);

unsafe fn shader(kind:u32, source:&CString)->Result<u32,String>{
    let s=glCreateShader(kind); if s==0{return Err("glCreateShader fehlgeschlagen".into())}
    let p=source.as_ptr(); glShaderSource(s,1,&p,ptr::null()); glCompileShader(s);
    let mut ok=0; glGetShaderiv(s,COMPILE_STATUS,&mut ok);
    if ok==0 { let mut n=0; glGetShaderiv(s,INFO_LOG_LENGTH,&mut n); let mut b=vec![0u8;n.max(1) as usize];
        glGetShaderInfoLog(s,n,ptr::null_mut(),b.as_mut_ptr().cast()); glDeleteShader(s);
        return Err(String::from_utf8_lossy(&b).trim_matches(char::from(0)).to_string()); }
    Ok(s)
}
unsafe fn create()->Result<Pipeline,String>{
    let vs_src=CString::new("attribute vec3 aPos; attribute vec4 aColor; attribute vec2 aUV; attribute vec2 aLight; varying vec4 vColor; varying vec2 vUV; varying vec2 vLight; void main(){gl_Position=vec4(aPos,1.0); vColor=aColor; vUV=aUV; vLight=aLight;}").unwrap();
    let fs_src=CString::new("precision mediump float; varying vec4 vColor; varying vec2 vUV; varying vec2 vLight; uniform sampler2D uAtlas; uniform sampler2D uLightmap; void main(){vec4 base=texture2D(uAtlas,vUV)*vColor; vec2 lightUV=clamp(vLight,vec2(0.03125),vec2(0.96875)); vec3 light=texture2D(uLightmap,lightUV).rgb; gl_FragColor=vec4(base.rgb*light,base.a);}").unwrap();
    let vs=shader(VERTEX_SHADER,&vs_src)?; let fs=match shader(FRAGMENT_SHADER,&fs_src){Ok(s)=>s,Err(e)=>{glDeleteShader(vs);return Err(e)}};
    let p=glCreateProgram(); if p==0{glDeleteShader(vs);glDeleteShader(fs);return Err("glCreateProgram fehlgeschlagen".into())}
    glAttachShader(p,vs);glAttachShader(p,fs);glLinkProgram(p);glDeleteShader(vs);glDeleteShader(fs);
    let mut ok=0;glGetProgramiv(p,LINK_STATUS,&mut ok);
    if ok==0 {let mut n=0;glGetProgramiv(p,INFO_LOG_LENGTH,&mut n);let mut b=vec![0u8;n.max(1) as usize];
        glGetProgramInfoLog(p,n,ptr::null_mut(),b.as_mut_ptr().cast());glDeleteProgram(p);
        return Err(String::from_utf8_lossy(&b).trim_matches(char::from(0)).to_string());}
    let pos=CString::new("aPos").unwrap();let col=CString::new("aColor").unwrap();let tex=CString::new("aUV").unwrap();let light_name=CString::new("aLight").unwrap();let sampler_name=CString::new("uAtlas").unwrap();let lightmap_name=CString::new("uLightmap").unwrap();
    let pi=glGetAttribLocation(p,pos.as_ptr());let ci=glGetAttribLocation(p,col.as_ptr());let ui=glGetAttribLocation(p,tex.as_ptr());let li=glGetAttribLocation(p,light_name.as_ptr());let si=glGetUniformLocation(p,sampler_name.as_ptr());let lsi=glGetUniformLocation(p,lightmap_name.as_ptr());
    if pi<0||ci<0||ui<0||li<0||si<0||lsi<0{glDeleteProgram(p);return Err("Shader-Attribute/Uniform fehlen".into())}
    let mut b=0;glGenBuffers(1,&mut b);if b==0{glDeleteProgram(p);return Err("GPU-Puffer konnte nicht erstellt werden".into())}
    Ok(Pipeline{program:p,buffer:b,position:pi as u32,color:ci as u32,uv:ui as u32,light:li as u32,sampler:si,lightmap_sampler:lsi})
}

struct AttribState{index:u32,enabled:c_int,size:c_int,kind:c_int,stride:c_int,normalized:c_int,buffer:c_int,pointer:*mut c_void}
unsafe fn save_attrib(i:u32)->AttribState{
    let(mut enabled,mut size,mut kind,mut stride,mut normalized,mut buffer)=(0,4,FLOAT as c_int,0,0,0);
    let mut pointer=ptr::null_mut();
    glGetVertexAttribiv(i,ATTRIB_ENABLED,&mut enabled);glGetVertexAttribiv(i,ATTRIB_SIZE,&mut size);
    glGetVertexAttribiv(i,ATTRIB_TYPE,&mut kind);glGetVertexAttribiv(i,ATTRIB_STRIDE,&mut stride);
    glGetVertexAttribiv(i,ATTRIB_NORMALIZED,&mut normalized);glGetVertexAttribiv(i,ATTRIB_BUFFER,&mut buffer);
    glGetVertexAttribPointerv(i,ATTRIB_POINTER,&mut pointer);
    AttribState{index:i,enabled,size,kind,stride,normalized,buffer,pointer}
}
unsafe fn restore_attrib(a:AttribState){
    glBindBuffer(ARRAY_BUFFER,a.buffer as u32);
    glVertexAttribPointer(a.index,a.size,a.kind as u32,a.normalized as u8,a.stride,a.pointer);
    if a.enabled==0{glDisableVertexAttribArray(a.index)}else{glEnableVertexAttribArray(a.index)}
}

/// Draw interleaved XYZ/RGBA vertices. The caller must be on the render thread
/// with a current GLES2 context. Failed initialization is retried next call.
pub fn draw(vertices:&[f32], transparent: bool)->Result<(),String>{
    if vertices.is_empty()||vertices.len()%33!=0{return Err("Mesh benötigt Dreiecke mit 11 Floats pro Vertex (XYZ + RGBA + UV + Licht)".into())}
    if vertices.len()>11*1_000_000{return Err("Mesh überschreitet das Größenlimit".into())}
    let atlas=ATLAS_TEXTURE.load(Ordering::Relaxed);
    let lightmap=LIGHTMAP_TEXTURE.load(Ordering::Relaxed);
    if atlas==0 || lightmap==0 { return Err("Minecraft-Atlas/Lightmap-Texturen noch nicht verfügbar".into()); }
    let mut slot=PIPELINE.lock().unwrap_or_else(|e|e.into_inner());
    // Do not cache failures: Pojav may make the GL context current slightly later.
    if slot.is_none(){*slot=Some(unsafe{create()}?);}
    let p=slot.as_ref().unwrap();
    unsafe{
        let(mut old_program,mut old_buffer,mut old_depth_func,mut old_active,mut old_blend_src,mut old_blend_dst)=(0,0,0,0,0,0);
        let mut old_depth_mask=1u8;
        glGetIntegerv(CURRENT_PROGRAM,&mut old_program);
        glGetIntegerv(ARRAY_BUFFER_BINDING,&mut old_buffer);
        glGetIntegerv(DEPTH_FUNC,&mut old_depth_func);
        glGetIntegerv(BLEND_SRC_RGB,&mut old_blend_src); glGetIntegerv(BLEND_DST_RGB,&mut old_blend_dst);
        let blend_was_enabled=glIsEnabled(BLEND)!=0;
        glGetIntegerv(ACTIVE_TEXTURE,&mut old_active);
        glActiveTexture(TEXTURE0); let mut old_texture0=0; glGetIntegerv(TEXTURE_BINDING_2D,&mut old_texture0);
        glActiveTexture(TEXTURE1); let mut old_texture1=0; glGetIntegerv(TEXTURE_BINDING_2D,&mut old_texture1);
        glGetBooleanv(DEPTH_WRITEMASK,&mut old_depth_mask);
        let depth_was_enabled=glIsEnabled(DEPTH_TEST)!=0;
        let old_pos=save_attrib(p.position);let old_col=save_attrib(p.color);let old_uv=save_attrib(p.uv);let old_light=save_attrib(p.light);
        // Replay after vanilla's opaque pass: equal surface depths pass,
        // while the existing depth buffer still rejects hidden geometry.
        glEnable(DEPTH_TEST);glDepthFunc(LEQUAL);glDepthMask(0);
        if transparent { glEnable(BLEND); glBlendFunc(SRC_ALPHA,ONE_MINUS_SRC_ALPHA); } else { glDisable(BLEND); }
        glUseProgram(p.program);glUniform1i(p.sampler,0);glUniform1i(p.lightmap_sampler,1);
        glActiveTexture(TEXTURE0);glBindTexture(TEXTURE_2D,atlas);
        glActiveTexture(TEXTURE1);glBindTexture(TEXTURE_2D,lightmap);
        glBindBuffer(ARRAY_BUFFER,p.buffer);
        glBufferData(ARRAY_BUFFER,(vertices.len()*std::mem::size_of::<f32>()) as isize,vertices.as_ptr().cast(),DYNAMIC_DRAW);
        let stride=(11*std::mem::size_of::<f32>()) as c_int;
        glEnableVertexAttribArray(p.position);glVertexAttribPointer(p.position,3,FLOAT,0,stride,ptr::null());
        glEnableVertexAttribArray(p.color);glVertexAttribPointer(p.color,4,FLOAT,0,stride,(3*std::mem::size_of::<f32>()) as *const c_void);
        glEnableVertexAttribArray(p.uv);glVertexAttribPointer(p.uv,2,FLOAT,0,stride,(7*std::mem::size_of::<f32>()) as *const c_void);
        glEnableVertexAttribArray(p.light);glVertexAttribPointer(p.light,2,FLOAT,0,stride,(9*std::mem::size_of::<f32>()) as *const c_void);
        glDrawArrays(TRIANGLES,0,(vertices.len()/11) as c_int);
        restore_attrib(old_light);restore_attrib(old_uv);restore_attrib(old_col);restore_attrib(old_pos);
        glDepthMask(old_depth_mask);glDepthFunc(old_depth_func as u32);
        glBlendFunc(old_blend_src as u32,old_blend_dst as u32);
        if blend_was_enabled { glEnable(BLEND); } else { glDisable(BLEND); }
        if !depth_was_enabled { glDisable(DEPTH_TEST); }
        glBindBuffer(ARRAY_BUFFER,old_buffer as u32);glUseProgram(old_program as u32);
        glActiveTexture(TEXTURE1);glBindTexture(TEXTURE_2D,old_texture1 as u32);
        glActiveTexture(TEXTURE0);glBindTexture(TEXTURE_2D,old_texture0 as u32);
        glActiveTexture(old_active as u32);
    }
    Ok(())
}
