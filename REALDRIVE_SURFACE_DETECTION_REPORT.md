# REALDRIVE — Centralized Surface & Road Boundary Detection System

## 1. Overview

The Centralized Surface & Road Boundary Detection System provides mathematical precision when mapping 3D world coordinates `(x, y, z)` to real-world roadway geometries, surface categories, friction coefficients, and boundary proximities.

The system is exposed via `WorldMapGenerator.getRoadContact(x: Float, z: Float, isRaining: Boolean): RoadContactResult`.

---

## 2. Mathematical Geometry & Multi-Zone Boundary Model

### 2.1 Segment Distance and Projection
For any point $P(x, z)$, the road network identifies candidate segments within a spatial bounding box. For each road segment defined by start node $A(x_1, z_1)$ and end node $B(x_2, z_2)$:
1. Vector $V = B - A$, Segment length $L = |V|$.
2. Normalized direction vector $\hat{u} = \frac{V}{L}$.
3. Vector $W = P - A$.
4. Projection scalar $t = \frac{W \cdot V}{L^2}$.
5. Clamped projection factor $t_c = \max(0, \min(1, t))$.
6. Closest point on segment centerline $C = A + t_c \cdot V$.
7. Perpendicular distance to centerline $d = |P - C|$.

### 2.2 Transverse Road Zones
The road cross-section with nominal width $W_{road}$ (e.g. 14.0m for highways, 10.0m for city avenues, 7.5m for rural roads) is divided into 5 distinct zones:

```
[  TERRAIN  ] [SIDEWALK] [KERB] [SHOULDER] [  LANE  |  LANE  ] [SHOULDER] [KERB] [SIDEWALK] [  TERRAIN  ]
<-----------> <--------> <----> <--------> <-----------------> <--------> <----> <--------> <----------->
   Off-Road     0.56*W   0.50*W   0.45*W       0.0 to 0.42*W      0.45*W   0.50*W   0.56*W      Off-Road
```

1. **Driving Lane ($d \le W_{road} \cdot 0.42$):**
   - Active driving surface.
   - Asphalt / Wet Asphalt / Cobblestone depending on district.
   - `isOnRoad = true`, `isShoulder = false`, `distanceToEdge = (W_{road} * 0.42) - d`.
2. **Road Shoulder ($W_{road} \cdot 0.42 < d \le W_{road} \cdot 0.50$):**
   - Hardened edge or unpaved run-off strip.
   - Gravel / Compacted shoulder.
   - `isOnRoad = true`, `isShoulder = true`, `distanceToEdge = (W_{road} * 0.50) - d`.
3. **Kerb / Boundary Strip ($W_{road} \cdot 0.50 < d \le W_{road} \cdot 0.56$):**
   - Raised edge transition (Kerb / Sidewalk in Megacity; gravel trap in Motorsport; dirt edge in countryside).
   - `isOnRoad = false`, `isShoulder = true`, `distanceToEdge = 0.0`.
4. **Pedestrian Sidewalk ($W_{road} \cdot 0.50 < d \le W_{road} \cdot 0.65$ in Urban Zones):**
   - Paver stones / Concrete slabs with low grip (`0.65f`) and higher rolling drag (`1.45f`).
5. **Off-Road Terrain ($d > W_{road} \cdot 0.56$ or $> W_{road} \cdot 0.65$):**
   - Natural terrain specific to district:
     - **Megacity:** Dense park grass (`GRASS`, grip 0.52f, drag 2.7f).
     - **Motorsport District:** Deep gravel runoff trap (`GRAVEL`, grip 0.48f, drag 3.4f).
     - **Desert & Coastal Highway:** Loose dry sand / coastal dunes (`SAND`, grip 0.40f, drag 3.8f).
     - **Mountain Pass & Countryside:** Uneven dirt and mud tracks (`DIRT` / `MUD`, grip 0.38f, drag 4.2f).

---

## 3. Surface Physics Parameter Specifications

The surface dictionary determines physical interactions across all vehicles:

| Surface Type | Base Grip ($\mu$) | Wet Grip Factor | Rolling Drag Mult ($C_{rr}$) | Max Capable Speed | Audio Profile |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **ASPHALT** | 1.00 | 0.82 | 1.00x | Vehicle Limit (380+ km/h) | Smooth hum |
| **CONCRETE** | 0.96 | 0.78 | 1.05x | Vehicle Limit (360+ km/h) | Rigid groove hum |
| **WET_ASPHALT** | 0.80 | 1.00 | 1.10x | 260 km/h | Wet hiss & spray |
| **COBBLESTONE** | 0.75 | 0.68 | 1.25x | 180 km/h | Rattle vibration |
| **SIDEWALK** | 0.65 | 0.60 | 1.45x | 80 km/h | Low-pitch curb thrum |
| **GRAVEL** | 0.58 | 0.52 | 2.50x | 70 km/h | Shingle rattle & spit |
| **GRASS** | 0.52 | 0.40 | 2.70x | 55 km/h | Muffled foliage churn |
| **DIRT** | 0.46 | 0.36 | 3.20x | 50 km/h | Deep earthen thud |
| **SAND** | 0.40 | 0.38 | 3.80x | 40 km/h | Soft hiss & heavy drag |
| **MUD** | 0.36 | 0.30 | 4.20x | 32 km/h | Squish churn & slip |
| **ICE** | 0.20 | 0.15 | 1.05x | 45 km/h | High-pitched glide |

---

## 4. 4-Wheel Contact Sampling Geometry

To eliminate artificial single-point snapping, the physics engine calculates coordinates for all 4 contact patches dynamically:

$$\text{Forward Vector} = [\sin(\theta), \cos(\theta)]$$
$$\text{Right Vector} = [\cos(\theta), -\sin(\theta)]$$

Given wheelbase $L = \text{length} \times 0.38$ and track width $W = \text{width} \times 0.42$:
- **Front-Left ($FL$):** $P + \text{Forward} \cdot L - \text{Right} \cdot W$
- **Front-Right ($FR$):** $P + \text{Forward} \cdot L + \text{Right} \cdot W$
- **Rear-Left ($RL$):** $P - \text{Forward} \cdot L - \text{Right} \cdot W$
- **Rear-Right ($RR$):** $P - \text{Forward} \cdot L + \text{Right} \cdot W$
- **Geometric Center:** $P$

Each contact result calculates its individual `RoadContactResult`. The engine then synthesizes:
$$\mu_{effective} = 0.25 \times (\mu_{FL} + \mu_{FR} + \mu_{RL} + \mu_{RR})$$
$$C_{drag} = 0.25 \times (C_{FL} + C_{FR} + C_{RL} + C_{RR})$$
$$\text{Off-Road Ratio} = \frac{\text{Count}(\text{Wheels off-road})}{4.0}$$
