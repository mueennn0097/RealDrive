package com.example.world

enum class RegionId(
    val displayName: String,
    val description: String,
    val unlockLevel: Int,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float
) {
    MEGACITY(
        displayName = "Modern Megacity",
        description = "Dense downtown towers, flyovers, tunnels, and neon avenues.",
        unlockLevel = 1,
        centerX = 0f,
        centerZ = 0f,
        radius = 480f
    ),
    COASTAL_HIGHWAY(
        displayName = "Coastal Highway",
        description = "Oceanfront cliffs, sunlit beaches, coastal bridges, and seaside towns.",
        unlockLevel = 1,
        centerX = -820f,
        centerZ = -60f,
        radius = 520f
    ),
    COUNTRYSIDE(
        displayName = "Countryside",
        description = "Rolling farmlands, quiet villages, and gravel rural shortcuts.",
        unlockLevel = 1,
        centerX = 760f,
        centerZ = 140f,
        radius = 480f
    ),
    MOTORSPORT_DISTRICT(
        displayName = "Motorsport District",
        description = "Pro GP circuit, 400m drag strip, drift arena, and rallycross course.",
        unlockLevel = 2,
        centerX = 0f,
        centerZ = -920f,
        radius = 480f
    ),
    MOUNTAIN_REGION(
        displayName = "Mountain Region",
        description = "High-elevation switchbacks, alpine forests, and cliffside touge runs.",
        unlockLevel = 3,
        centerX = 80f,
        centerZ = 920f,
        radius = 540f
    ),
    DESERT(
        displayName = "Redline Desert",
        description = "Open sand dunes, straight high-speed desert highways, and fuel depots.",
        unlockLevel = 4,
        centerX = 860f,
        centerZ = -840f,
        radius = 540f
    )
}

enum class SurfaceType(
    val displayName: String,
    val baseGrip: Float,
    val rollingDrag: Float,
    val bumpiness: Float
) {
    ASPHALT("Asphalt", 1.00f, 0.014f, 0.004f),
    WET_ASPHALT("Wet Asphalt", 0.78f, 0.018f, 0.005f),
    CONCRETE("Concrete", 0.96f, 0.015f, 0.008f),
    GRAVEL("Gravel", 0.64f, 0.048f, 0.038f),
    SAND("Sand", 0.48f, 0.078f, 0.045f),
    GRASS("Grass", 0.52f, 0.055f, 0.032f),
    MUD("Mud", 0.38f, 0.098f, 0.055f),
    DIRT("Dirt", 0.60f, 0.046f, 0.028f),
    SIDEWALK("Sidewalk", 0.82f, 0.028f, 0.025f)
}

data class RoadContactResult(
    val surface: SurfaceType,
    val isOnRoad: Boolean,
    val isNearEdge: Boolean,
    val distToEdgeMeters: Float,
    val nearestRoadSegment: RoadSegment?,
    val isWater: Boolean
)

data class RoadNode(
    val id: String,
    val x: Float,
    val z: Float,
    val hasTrafficLight: Boolean = false,
    val region: RegionId
)

data class RoadSegment(
    val id: String,
    val fromId: String,
    val toId: String,
    val width: Float,
    val surface: SurfaceType,
    val speedLimitKmh: Int,
    val region: RegionId,
    val isBridge: Boolean = false,
    val isTunnel: Boolean = false,
    val hasStreetlights: Boolean = true,
    val twoWay: Boolean = true
)

enum class LandmarkType(val label: String) {
    GARAGE("Garage & Customization"),
    FUEL_STATION("Fuel Station"),
    REPAIR_SERVICE("Repair & Tire Service"),
    RACE_HUB("Racing Event Hub"),
    VIEWPOINT("Scenic Viewpoint"),
    PARKING("Parking Facility")
}

data class WorldLandmark(
    val id: String,
    val name: String,
    val type: LandmarkType,
    val region: RegionId,
    val x: Float,
    val z: Float,
    val radius: Float = 24f
)

data class WorldBuilding(
    val id: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val yawDeg: Float = 0f,
    val style: BuildingStyle,
    val region: RegionId
)

enum class BuildingStyle {
    SKYSCRAPER_GLASS,
    HIGHRISE_APARTMENT,
    COMMERCIAL_PLAZA,
    PARKING_DECK,
    COASTAL_VILLA,
    MOUNTAIN_CHALET,
    FARM_BARN,
    DESERT_INDUSTRIAL,
    FUEL_CANOPY,
    REPAIR_GARAGE,
    PIT_GRANDSTAND,
    BILLBOARD
}

data class WorldProp(
    val x: Float,
    val z: Float,
    val kind: PropKind,
    val scale: Float = 1f,
    val yawDeg: Float = 0f
)

enum class PropKind(
    val isSolid: Boolean = true,
    val collisionRadius: Float = 0.6f
) {
    PINE_TREE(isSolid = true, collisionRadius = 0.8f),
    PALM_TREE(isSolid = true, collisionRadius = 0.5f),
    OAK_TREE(isSolid = true, collisionRadius = 1.1f),
    ROCK_FORMATION(isSolid = true, collisionRadius = 1.4f),
    DESERT_CACTUS(isSolid = true, collisionRadius = 0.4f),
    GRANDSTAND_TOWER(isSolid = true, collisionRadius = 2.5f),
    LIGHTHOUSE(isSolid = true, collisionRadius = 3.5f),
    ROADSIDE_MAPLE(isSolid = true, collisionRadius = 0.7f),
    AVENUE_CYPRESS(isSolid = true, collisionRadius = 0.5f),
    FLOWERING_CHERRY(isSolid = true, collisionRadius = 0.5f),
    ROADSIDE_SHRUB(isSolid = false, collisionRadius = 0.0f),
    FLOWER_BED(isSolid = false, collisionRadius = 0.0f),
    GARDEN_PLANTER(isSolid = true, collisionRadius = 0.8f),
    GUARDRAIL_BARRIER(isSolid = true, collisionRadius = 0.6f),
    CONCRETE_WALL_BARRIER(isSolid = true, collisionRadius = 0.8f)
}

data class SolidCollider(
    val id: String,
    val x: Float,
    val z: Float,
    val halfWidth: Float,
    val halfDepth: Float,
    val yawRad: Float = 0f,
    val height: Float = 6f,
    val isBarrier: Boolean = false,
    val restitution: Float = 0.22f
)

data class RoadBarrierPiece(
    val id: String,
    val x: Float,
    val z: Float,
    val halfThickness: Float,
    val halfLength: Float,
    val yawRad: Float,
    val isConcreteWall: Boolean,
    val isDeadEndCap: Boolean = false,
    val isAccentAlt: Boolean = false
)

data class GpsRoute(
    val nodeIds: List<String>,
    val waypoints: List<Pair<Float, Float>>,
    val totalDistanceMeters: Float,
    val estimatedMinutes: Float,
    val destinationName: String
)
