mod renderer;

use jni::objects::JClass;
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;
use renderer::RendererCore;
use std::sync::{Mutex, OnceLock};

static CORE: OnceLock<Mutex<RendererCore>> = OnceLock::new();

fn core() -> &'static Mutex<RendererCore> {
    CORE.get_or_init(|| Mutex::new(RendererCore::new()))
}

fn with_core<T>(operation: impl FnOnce(&mut RendererCore) -> T) -> T {
    let mut guard = core().lock().unwrap_or_else(|poisoned| poisoned.into_inner());
    operation(&mut guard)
}

fn to_java_string(mut env: JNIEnv, value: String) -> jstring {
    env.new_string(value)
        .expect("could not create Java string")
        .into_raw()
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
    with_core(|renderer| {
        let mut config = renderer.config().clone();
        config.render_distance = distance.clamp(2, 32) as u8;
        renderer.set_config(config);
    });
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
