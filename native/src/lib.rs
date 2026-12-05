use ash::{vk, Entry};
use jni::objects::JClass;
use jni::sys::jstring;
use jni::JNIEnv;
use std::ffi::{CStr, CString};

fn to_java_string(mut env: JNIEnv, value: String) -> jstring {
    env.new_string(value)
        .expect("could not create Java string")
        .into_raw()
}

fn probe_vulkan() -> Result<String, String> {
    // Load the platform Vulkan loader dynamically (libvulkan.so on Android).
    let entry = unsafe { Entry::load() }
        .map_err(|error| format!("Vulkan loader unavailable: {error}"))?;

    let app_name = CString::new("RustVulkan").expect("static app name");
    let app_info = vk::ApplicationInfo::default()
        .application_name(&app_name)
        .application_version(1)
        .engine_name(&app_name)
        .engine_version(1)
        .api_version(vk::API_VERSION_1_0);

    let create_info = vk::InstanceCreateInfo::default().application_info(&app_info);
    let instance = unsafe { entry.create_instance(&create_info, None) }
        .map_err(|error| format!("Vulkan instance creation failed: {error:?}"))?;

    let result = (|| {
        let devices = unsafe { instance.enumerate_physical_devices() }
            .map_err(|error| format!("Could not enumerate Vulkan devices: {error:?}"))?;

        if devices.is_empty() {
            return Err("Vulkan loader found, but no Vulkan physical device was reported".to_string());
        }

        let mut lines = vec![format!("Vulkan devices found: {}", devices.len())];
        for (index, device) in devices.iter().enumerate() {
            let properties = unsafe { instance.get_physical_device_properties(*device) };
            let name = unsafe { CStr::from_ptr(properties.device_name.as_ptr()) }
                .to_string_lossy();
            let major = vk::api_version_major(properties.api_version);
            let minor = vk::api_version_minor(properties.api_version);
            lines.push(format!("{index}: {name} (Vulkan {major}.{minor})"));
        }
        Ok(lines.join("\n"))
    })();

    unsafe { instance.destroy_instance(None) };
    result
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_probe(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    to_java_string(env, "Rust native bridge connected".to_string())
}

#[no_mangle]
pub extern "system" fn Java_com_endzrtpgg_rustvulkan_NativeBridge_vulkanProbe(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let result = probe_vulkan().unwrap_or_else(|error| error);
    to_java_string(env, result)
}
