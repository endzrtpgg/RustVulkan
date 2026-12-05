use jni::objects::JClass;
use jni::sys::jstring;
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_probe(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("Rust native bridge connected")
        .expect("could not create Java string")
        .into_raw()
}
