mod renderer;

use jni::objects::JClass;
use jni::sys::jstring;
use jni::JNIEnv;
use renderer::RendererCore;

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
    let core = RendererCore::new();
    to_java_string(env, core.status_message().to_string())
}
