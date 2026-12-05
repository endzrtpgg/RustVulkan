//! Core state and configuration for the Rust renderer.
//!
//! This module deliberately has no graphics API dependency yet. The next
//! implementation stage can attach a GLES backend without changing the
//! renderer's public configuration model.

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RendererState {
    Ready,
    BackendNotConnected,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RendererConfig {
    pub render_distance: u8,
    pub entity_distance_percent: u16,
    pub target_fps: u16,
    pub vsync: bool,
}

impl Default for RendererConfig {
    fn default() -> Self {
        Self {
            render_distance: 8,
            entity_distance_percent: 100,
            target_fps: 60,
            vsync: true,
        }
    }
}

#[derive(Debug)]
pub struct RendererCore {
    config: RendererConfig,
    state: RendererState,
    frames_started: u64,
}

impl RendererCore {
    pub fn new() -> Self {
        Self {
            config: RendererConfig::default(),
            state: RendererState::BackendNotConnected,
            frames_started: 0,
        }
    }

    pub fn state(&self) -> RendererState {
        self.state
    }

    pub fn config(&self) -> &RendererConfig {
        &self.config
    }

    pub fn set_config(&mut self, config: RendererConfig) {
        self.config = RendererConfig {
            render_distance: config.render_distance.clamp(2, 32),
            entity_distance_percent: config.entity_distance_percent.clamp(50, 500),
            target_fps: config.target_fps.clamp(30, 500),
            vsync: config.vsync,
        };
    }

    /// Starts bookkeeping for a frame. Actual GPU work is added with the backend.
    pub fn begin_frame(&mut self) {
        self.frames_started = self.frames_started.saturating_add(1);
    }

    pub fn frames_started(&self) -> u64 {
        self.frames_started
    }

    pub fn status_message(&self) -> &'static str {
        match self.state {
            RendererState::Ready => "Rust renderer core ready",
            RendererState::BackendNotConnected => {
                "Rust renderer core ready; OpenGL ES backend not connected"
            }
        }
    }
}

impl Default for RendererCore {
    fn default() -> Self {
        Self::new()
    }
}

#[cfg(test)]
mod tests {
    use super::{RendererConfig, RendererCore, RendererState};

    #[test]
    fn defaults_are_safe_for_initial_integration() {
        let core = RendererCore::new();
        assert_eq!(core.state(), RendererState::BackendNotConnected);
        assert_eq!(core.config(), &RendererConfig::default());
    }

    #[test]
    fn configuration_values_are_clamped() {
        let mut core = RendererCore::new();
        core.set_config(RendererConfig {
            render_distance: 255,
            entity_distance_percent: 1,
            target_fps: 1,
            vsync: false,
        });

        assert_eq!(core.config().render_distance, 32);
        assert_eq!(core.config().entity_distance_percent, 50);
        assert_eq!(core.config().target_fps, 30);
        assert!(!core.config().vsync);
    }

    #[test]
    fn frame_counter_saturates_normally() {
        let mut core = RendererCore::new();
        core.begin_frame();
        core.begin_frame();
        assert_eq!(core.frames_started(), 2);
    }
}
