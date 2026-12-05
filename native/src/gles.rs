//! Minimal OpenGL ES 2.0 context probe for Android.
//!
//! These functions must only be called on a thread where Pojav/Minecraft has
//! already made its EGL context current. This module does not create an EGL
//! context and does not replace Minecraft's renderer.

use std::ffi::CStr;
use std::os::raw::{c_char, c_uchar};

const GL_VERSION: u32 = 0x1F02;
const GL_RENDERER: u32 = 0x1F01;

#[link(name = "GLESv2")]
unsafe extern "C" {
    fn glGetString(name: u32) -> *const c_uchar;
}

fn gl_string(name: u32) -> Option<String> {
    // SAFETY: glGetString is valid only when a GLES context is current. The
    // caller is responsible for invoking this module from that render thread.
    let value = unsafe { glGetString(name) };
    if value.is_null() {
        return None;
    }
    // SAFETY: OpenGL ES returns a NUL-terminated static string for valid enums.
    let text = unsafe { CStr::from_ptr(value.cast::<c_char>()) };
    Some(text.to_string_lossy().into_owned())
}

/// Returns the active GLES version and renderer, or None without a current context.
pub fn context_info() -> Option<String> {
    let version = gl_string(GL_VERSION)?;
    let renderer = gl_string(GL_RENDERER)?;
    Some(format!("OpenGL ES: {version} | GPU: {renderer}"))
}
