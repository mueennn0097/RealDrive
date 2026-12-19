# ROAD PHYSICS AUDIT — REALDRIVE

## 1. Surface Detection & Friction System
- **Surfaces Supported**: ASPHALT, WET_ASPHALT, CONCRETE, GRAVEL, SAND, GRASS, MUD.
- **Physics Integration**: `VehiclePhysics.kt` queries `OpenWorldData.getSurfaceAt(x, z, isRaining)` at each vehicle position.
- **Grip & Resistance**: Each surface type defines specific base grip coefficients, rolling resistance, and suspension bumpiness. Wet asphalt reduces grip naturally (`0.78f`), while off-road surfaces (gravel, sand, mud) increase rolling drag and reduce traction.

## 2. Road Boundary & Edge Handling
- Road segments are geometrically evaluated (`getRoadInfoAt`) to determine lane width, speed limits, and surface boundaries.
- Vehicles driving off-road encounter natural terrain drag and reduced traction without artificial invisible walls.
