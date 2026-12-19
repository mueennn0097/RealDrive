# REALDRIVE — FEATURE INVENTORY

## 1. Core Systems & Architecture
- **Engine**: OpenGL ES 3.0 Real-Time 3D Renderer (`RealDriveRenderer.kt`, `ShaderProgram.kt`, `GlbGpuLoader.kt`) with PBR shaders, clearcoat reflections, and dynamic lighting.
- **Physics**: Real-time vehicle dynamics (`VehiclePhysicsState.kt`) supporting acceleration, braking, drifting, suspension compression, weight transfer, and collision detection.
- **State Management**: MVVM Architecture with `GameViewModel` managing game state, player profile, inventory, economy, settings, and navigation.
- **Persistence**: Moshi-serialized local save storage (`GameSaveData`) persisting player currency, owned vehicles, active upgrades, career progress, settings, and statistics.

## 2. Screens & Navigation (`AppScreen`)
- **MAIN_MENU**: Title banner, motorsport section background, quick start, garage, career events, world map, settings, profile/economy, quit.
- **DRIVING**: Open-world 3D driving view with interactive HUD, speedometers, minimap, gear selector, telemetry, and touch/gamepad controls.
- **GARAGE**: 3-zone landscape 3D showroom with turntable rotation, 21 vehicle specs, purchase modal, customization, and upgrade tabs.
- **CAREER_EVENTS**: Career mode events (Circuit, Street, Drag, Drift, Time Trial, Off-road) with difficulty tiers, rewards, and status tracking.
- **WORLD_MAP**: Open-world map with interactive navigation markers, service stations, and GPS routing.
- **STATISTICS**: Player profile, financial earnings/spending history, driving distance, race wins, and achievements.
- **SETTINGS**: Comprehensive configuration panels for appearance/themes (Dark/Light), graphics quality presets, camera rigs, audio mixer, display/units, and time/weather.

## 3. Vehicles & Customization
- **Vehicle Catalog**: 21 high-detail vehicle models (Sedans, Sports cars, Hypercars, SUVs, Rally, Trucks) loaded via GLB loader with PBR materials.
- **Customization**: Paint colors, wheel styles, window tints, spoilers, and performance upgrades.
- **Economy**: In-game currency transactions, vehicle pricing, purchase validation, and ownership tracking.
