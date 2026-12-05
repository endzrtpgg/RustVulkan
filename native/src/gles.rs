//! Small GLES2 renderer owned by Rust. It draws a diagnostic triangle into the
//! current framebuffer and restores the GL state it changes. It is a renderer
//! proof-of-life, not a replacement for Minecraft's world renderer.

use std::ffi::{c_void, CString};
use std::os::raw::{c_char, c_float, c_int, c_uchar};
use std::ptr;
use std::sync::OnceLock;

const GL_VERSION: u32 = 0x1F02;
const GL_RENDERER: u32 = 0x1F01;
const GL_VERTEX_SHADER: u32 = 0x8B31;
const GL_FRAGMENT_SHADER: u32 = 0x8B30;
const GL_COMPILE_STATUS: u32 = 0x8B81;
const GL_LINK_STATUS: u32 = 0x8B82;
const GL_INFO_LOG_LENGTH: u32 = 0x8B84;
const GL_ARRAY_BUFFER: u32 = 0x8892;
const GL_ARRAY_BUFFER_BINDING: u32 = 0x8894;
const GL_STATIC_DRAW: u32 = 0x88E4;
const GL_FLOAT: u32 = 0x1406;
const GL_TRIANGLES: u32 = 0x0004;
const GL_CURRENT_PROGRAM: u32 = 0x8B8D;
const GL_VERTEX_ATTRIB_ARRAY_ENABLED: u32 = 0x8622;
const GL_VERTEX_ATTRIB_ARRAY_SIZE: u32 = 0x8623;
const GL_VERTEX_ATTRIB_ARRAY_STRIDE: u32 = 0x8624;
const GL_VERTEX_ATTRIB_ARRAY_TYPE: u32 = 0x8625;
const GL_VERTEX_ATTRIB_ARRAY_NORMALIZED: u32 = 0x886A;
const GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING: u32 = 0x889F;
const GL_DEPTH_TEST: u32 = 0x0B71;
const GL_BLEND: u32 = 0x0BE2;
const GL_CULL_FACE: u32 = 0x0B44;
const GL_SCISSOR_TEST: u32 = 0x0C11;

#[link(name = "GLESv2")]
unsafe extern "C" {
    fn glGetString(name: u32) -> *const c_uchar;
    fn glGetIntegerv(name: u32, value: *mut c_int);
    fn glGetBooleanv(name: u32, value: *mut c_uchar);
    fn glGetVertexAttribiv(index: u32, pname: u32, value: *mut c_int);
    fn glGetVertexAttribPointerv(index: u32, pname: u32, pointer: *mut *mut c_void);
    fn glIsEnabled(cap: u32) -> u8;
    fn glEnable(cap: u32);
    fn glDisable(cap: u32);
    fn glCreateShader(kind: u32) -> u32;
    fn glShaderSource(shader: u32, count: c_int, strings: *const *const c_char, lengths: *const c_int);
    fn glCompileShader(shader: u32);
    fn glGetShaderiv(shader: u32, pname: u32, value: *mut c_int);
    fn glGetShaderInfoLog(shader: u32, max: c_int, length: *mut c_int, log: *mut c_char);
    fn glDeleteShader(shader: u32);
    fn glCreateProgram() -> u32;
    fn glAttachShader(program: u32, shader: u32);
    fn glLinkProgram(program: u32);
    fn glGetProgramiv(program: u32, pname: u32, value: *mut c_int);
    fn glGetProgramInfoLog(program: u32, max: c_int, length: *mut c_int, log: *mut c_char);
    fn glUseProgram(program: u32);
    fn glGenBuffers(count: c_int, buffers: *mut u32);
    fn glBindBuffer(target: u32, buffer: u32);
    fn glBufferData(target: u32, size: isize, data: *const c_void, usage: u32);
    fn glGetAttribLocation(program: u32, name: *const c_char) -> c_int;
    fn glEnableVertexAttribArray(index: u32);
    fn glDisableVertexAttribArray(index: u32);
    fn glVertexAttribPointer(index: u32, size: c_int, kind: u32, normalized: u8, stride: c_int, pointer: *const c_void);
    fn glDrawArrays(mode: u32, first: c_int, count: c_int);
}

fn gl_string(name: u32) -> Option<String> {
    // SAFETY: caller must have a current GLES context.
    let value = unsafe { glGetString(name) };
    if value.is_null() { return None; }
    // SAFETY: GLES returns a NUL-terminated string for these enums.
    Some(unsafe { std::ffi::CStr::from_ptr(value.cast::<c_char>()) }.to_string_lossy().into_owned())
}

pub fn context_info() -> Option<String> {
    Some(format!("OpenGL ES: {} | GPU: {}",
        gl_string(GL_VERSION)?, gl_string(GL_RENDERER)?))
}

struct GlesRenderer { program: u32, buffer: u32, position: u32 }
static RENDERER: OnceLock<Result<GlesRenderer, String>> = OnceLock::new();

unsafe fn compile_shader(kind: u32, source: &CString) -> Result<u32, String> {
    let shader = glCreateShader(kind);
    if shader == 0 { return Err("glCreateShader returned 0".into()); }
    let source_ptr = source.as_ptr();
    glShaderSource(shader, 1, &source_ptr, ptr::null());
    glCompileShader(shader);
    let mut ok = 0;
    glGetShaderiv(shader, GL_COMPILE_STATUS, &mut ok);
    if ok == 0 {
        let mut len = 0;
        glGetShaderiv(shader, GL_INFO_LOG_LENGTH, &mut len);
        let mut log = vec![0u8; len.max(1) as usize];
        glGetShaderInfoLog(shader, len, ptr::null_mut(), log.as_mut_ptr().cast());
        glDeleteShader(shader);
        return Err(String::from_utf8_lossy(&log).into_owned());
    }
    Ok(shader)
}

unsafe fn create_renderer() -> Result<GlesRenderer, String> {
    let vertex = CString::new("attribute vec2 aPos; void main(){ gl_Position=vec4(aPos,0.0,1.0); }").unwrap();
    let fragment = CString::new("precision mediump float; void main(){ gl_FragColor=vec4(0.20,0.95,0.55,1.0); }").unwrap();
    let vs = compile_shader(GL_VERTEX_SHADER, &vertex)?;
    let fs = match compile_shader(GL_FRAGMENT_SHADER, &fragment) {
        Ok(shader) => shader,
        Err(error) => { glDeleteShader(vs); return Err(error); }
    };
    let program = glCreateProgram();
    glAttachShader(program, vs);
    glAttachShader(program, fs);
    glLinkProgram(program);
    glDeleteShader(vs);
    glDeleteShader(fs);
    let mut linked = 0;
    glGetProgramiv(program, GL_LINK_STATUS, &mut linked);
    if linked == 0 {
        let mut len = 0;
        glGetProgramiv(program, GL_INFO_LOG_LENGTH, &mut len);
        let mut log = vec![0u8; len.max(1) as usize];
        glGetProgramInfoLog(program, len, ptr::null_mut(), log.as_mut_ptr().cast());
        return Err(String::from_utf8_lossy(&log).into_owned());
    }
    let name = CString::new("aPos").unwrap();
    let position = glGetAttribLocation(program, name.as_ptr());
    if position < 0 { return Err("aPos attribute missing".into()); }
    let vertices: [f32; 6] = [0.78, 0.78, 0.96, 0.78, 0.87, 0.94];
    let mut buffer = 0;
    glGenBuffers(1, &mut buffer);
    glBindBuffer(GL_ARRAY_BUFFER, buffer);
    glBufferData(GL_ARRAY_BUFFER, std::mem::size_of_val(&vertices) as isize,
        vertices.as_ptr().cast(), GL_STATIC_DRAW);
    Ok(GlesRenderer { program, buffer, position: position as u32 })
}

/// Draws a small Rust-owned GPU triangle in the upper-right corner.
/// Call only from Minecraft's render thread with its GLES context current.
pub fn draw_diagnostic_triangle() -> Result<(), String> {
    // SAFETY: caller guarantees a current GLES context on the render thread.
    unsafe {
        let renderer = RENDERER.get_or_init(|| create_renderer()) .as_ref()
            .map_err(Clone::clone)?;
        let mut old_program = 0;
        let mut old_array_buffer = 0;
        glGetIntegerv(GL_CURRENT_PROGRAM, &mut old_program);
        glGetIntegerv(GL_ARRAY_BUFFER_BINDING, &mut old_array_buffer);

        let index = renderer.position;
        let mut old_enabled = 0;
        let mut old_size = 4;
        let mut old_type = GL_FLOAT as c_int;
        let mut old_stride = 0;
        let mut old_normalized = 0;
        let mut old_attrib_buffer = 0;
        let mut old_pointer: *mut c_void = ptr::null_mut();
        glGetVertexAttribiv(index, GL_VERTEX_ATTRIB_ARRAY_ENABLED, &mut old_enabled);
        glGetVertexAttribiv(index, GL_VERTEX_ATTRIB_ARRAY_SIZE, &mut old_size);
        glGetVertexAttribiv(index, GL_VERTEX_ATTRIB_ARRAY_TYPE, &mut old_type);
        glGetVertexAttribiv(index, GL_VERTEX_ATTRIB_ARRAY_STRIDE, &mut old_stride);
        glGetVertexAttribiv(index, GL_VERTEX_ATTRIB_ARRAY_NORMALIZED, &mut old_normalized);
        glGetVertexAttribiv(index, GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING, &mut old_attrib_buffer);
        glGetVertexAttribPointerv(index, 0x8645, &mut old_pointer);

        let depth = glIsEnabled(GL_DEPTH_TEST) != 0;
        let blend = glIsEnabled(GL_BLEND) != 0;
        let cull = glIsEnabled(GL_CULL_FACE) != 0;
        let scissor = glIsEnabled(GL_SCISSOR_TEST) != 0;
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_BLEND);
        glDisable(GL_CULL_FACE);
        glDisable(GL_SCISSOR_TEST);

        glUseProgram(renderer.program);
        glBindBuffer(GL_ARRAY_BUFFER, renderer.buffer);
        glEnableVertexAttribArray(index);
        glVertexAttribPointer(index, 2, GL_FLOAT, 0, 0, ptr::null());
        glDrawArrays(GL_TRIANGLES, 0, 3);

        glBindBuffer(GL_ARRAY_BUFFER, old_attrib_buffer as u32);
        glVertexAttribPointer(index, old_size, old_type as u32, old_normalized as u8,
            old_stride, old_pointer.cast_const());
        if old_enabled == 0 { glDisableVertexAttribArray(index); } else { glEnableVertexAttribArray(index); }
        glBindBuffer(GL_ARRAY_BUFFER, old_array_buffer as u32);
        glUseProgram(old_program as u32);
        if depth { glEnable(GL_DEPTH_TEST); }
        if blend { glEnable(GL_BLEND); }
        if cull { glEnable(GL_CULL_FACE); }
        if scissor { glEnable(GL_SCISSOR_TEST); }
    }
    Ok(())
}
