mod renderer;
mod gles;
mod mesh;

use jni::objects::{JClass, JFloatArray};
use jni::sys::{jboolean, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use renderer::{RendererConfig, RendererCore};
use std::sync::{Mutex, OnceLock};

static CORE: OnceLock<Mutex<RendererCore>> = OnceLock::new();
fn core() -> &'static Mutex<RendererCore> { CORE.get_or_init(|| Mutex::new(RendererCore::new())) }
fn with_core<T>(operation: impl FnOnce(&mut RendererCore) -> T) -> T {
    let mut guard = core().lock().unwrap_or_else(|poisoned| poisoned.into_inner());
    operation(&mut guard)
}
fn to_java_string(env: JNIEnv, value: String) -> jstring {
    env.new_string(value).expect("could not create Java string").into_raw()
}
fn update_config(update: impl FnOnce(&mut RendererConfig)) {
    with_core(|renderer| { let mut config=renderer.config().clone(); update(&mut config); renderer.set_config(config); });
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_glesInfo(env: JNIEnv, _class: JClass) -> jstring {
    to_java_string(env, gles::context_info().unwrap_or_else(|| "Kein aktiver OpenGL-ES-Kontext auf diesem Thread".to_string()))
}
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_drawDiagnosticTriangle(env: JNIEnv, _class: JClass) -> jstring {
    let status=match gles::draw_diagnostic_triangle(){Ok(())=>"Rust GLES renderer: Dreieck gezeichnet".to_string(),Err(e)=>format!("Rust GLES renderer: {e}")};
    to_java_string(env,status)
}

/// Java supplies interleaved XYZ/RGBA floats, three vertices per triangle.
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_drawColoredMesh(
    mut env: JNIEnv, _class: JClass, vertices: JFloatArray
) -> jstring {
    let result=(|| -> Result<String,String> {
        let len=env.get_array_length(&vertices).map_err(|e|e.to_string())? as usize;
        if len==0 || len%21!=0 { return Err("Mesh-Format: XYZ+RGBA, 7 Floats pro Vertex, 3 Vertices pro Dreieck".into()); }
        if len>7_000_000 { return Err("Mesh zu groß (Limit: 1 Million Vertices)".into()); }
        let mut data=vec![0.0f32;len];
        env.get_float_array_region(&vertices,0,&mut data).map_err(|e|e.to_string())?;
        mesh::draw(&data, false)?;
        Ok(format!("Rust GLES: {} Dreiecke gerendert",len/21))
    })();
    to_java_string(env,result.unwrap_or_else(|e|format!("Rust GLES Mesh-Fehler: {e}")))
}

/// Stores OpenGL texture handles supplied by Minecraft's render thread.
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setTextureIds(
    _env: JNIEnv, _class: JClass, atlas: jint, lightmap: jint
) {
    mesh::set_textures(atlas.max(0) as u32, lightmap.max(0) as u32);
}

/// Fast JNI entry used once per frame for the combined visible chunk mesh.
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_drawChunkMesh(
    mut env: JNIEnv, _class: JClass, vertices: JFloatArray, transparent: jboolean
) {
    let Ok(len) = env.get_array_length(&vertices) else { return; };
    let len = len as usize;
    if len == 0 || len % 33 != 0 || len > 11_000_000 { return; }
    let mut data = vec![0.0f32; len];
    if env.get_float_array_region(&vertices, 0, &mut data).is_ok() {
        let _ = mesh::draw(&data, transparent != JNI_FALSE);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_probe(env: JNIEnv, _class: JClass) -> jstring {
    to_java_string(env,with_core(|r|r.status_message().to_string()))
}
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_renderDistance(_env: JNIEnv,_class: JClass)->jint { with_core(|r|r.config().render_distance as jint) }
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setRenderDistance(_env: JNIEnv,_class: JClass,distance:jint) { update_config(|c|c.render_distance=distance.clamp(2,32) as u8); }
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_entityDistancePercent(_env: JNIEnv,_class: JClass)->jint { with_core(|r|r.config().entity_distance_percent as jint) }
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setEntityDistancePercent(_env: JNIEnv,_class: JClass,percent:jint) { update_config(|c|c.entity_distance_percent=percent.clamp(50,500) as u16); }
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_targetFps(_env: JNIEnv,_class: JClass)->jint { with_core(|r|r.config().target_fps as jint) }
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setTargetFps(_env: JNIEnv,_class: JClass,fps:jint) { update_config(|c|c.target_fps=fps.clamp(30,500) as u16); }
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_vsync(_env: JNIEnv,_class: JClass)->jboolean { with_core(|r|if r.config().vsync{JNI_TRUE}else{JNI_FALSE}) }
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setVsync(_env: JNIEnv,_class: JClass,enabled:jboolean) { update_config(|c|c.vsync=enabled!=JNI_FALSE); }
#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_beginFrame(_env: JNIEnv,_class: JClass)->jlong {
    with_core(|r|{r.begin_frame();r.frames_started() as jlong})
}
