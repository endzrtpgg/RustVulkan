mod renderer;
mod gles;

use jni::objects::JClass;
use jni::sys::{jboolean, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use renderer::{RendererConfig, RendererCore};
use std::sync::{Mutex, OnceLock};

static CORE: OnceLock<Mutex<RendererCore>> = OnceLock::new();

fn core() -> &'static Mutex<RendererCore> {
    CORE.get_or_init(|| Mutex::new(RendererCore::new()))
}

fn with_core<T>(operation: impl FnOnce(&mut RendererCore) -> T) -> T {
    let mut guard = core().lock().unwrap_or_else(|poisoned| poisoned.into_inner());
    operation(&mut guard)
}

fn to_java_string(env: JNIEnv, value: String) -> jstring {
    env.new_string(value)
        .expect("could not create Java string")
        .into_raw()
}

fn update_config(update: impl FnOnce(&mut RendererConfig)) {
    with_core(|renderer| {
        let mut config = renderer.config().clone();
        update(&mut config);
        renderer.set_config(config);
    });
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_glesInfo(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let status = gles::context_info()
        .unwrap_or_else(|| "Kein aktiver OpenGL-ES-Kontext auf diesem Thread".to_string());
    to_java_string(env, status)
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_drawDiagnosticTriangle(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let status = match gles::draw_diagnostic_triangle() {
        Ok(()) => "Rust GLES renderer: Dreieck gezeichnet".to_string(),
        Err(error) => format!("Rust GLES renderer: {error}"),
    };
    to_java_string(env, status)
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_probe(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let status = with_core(|renderer| renderer.status_message().to_string());
    to_java_string(env, status)
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_renderDistance(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    with_core(|renderer| renderer.config().render_distance as jint)
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setRenderDistance(
    _env: JNIEnv,
    _class: JClass,
    distance: jint,
) {
    update_config(|config| config.render_distance = distance.clamp(2, 32) as u8);
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_entityDistancePercent(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    with_core(|renderer| renderer.config().entity_distance_percent as jint)
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setEntityDistancePercent(
    _env: JNIEnv,
    _class: JClass,
    percent: jint,
) {
    update_config(|config| config.entity_distance_percent = percent.clamp(50, 500) as u16);
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_targetFps(
    _env: JNIEnv,
    _class: JClass,
) -> jint {
    with_core(|renderer| renderer.config().target_fps as jint)
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setTargetFps(
    _env: JNIEnv,
    _class: JClass,
    fps: jint,
) {
    update_config(|config| config.target_fps = fps.clamp(30, 500) as u16);
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_vsync(
    _env: JNIEnv,
    _class: JClass,
) -> jboolean {
    with_core(|renderer| if renderer.config().vsync { JNI_TRUE } else { JNI_FALSE })
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_setVsync(
    _env: JNIEnv,
    _class: JClass,
    enabled: jboolean,
) {
    update_config(|config| config.vsync = enabled != JNI_FALSE);
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_beginFrame(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    with_core(|renderer| {
        renderer.begin_frame();
        renderer.frames_started() as jlong
    })
}
