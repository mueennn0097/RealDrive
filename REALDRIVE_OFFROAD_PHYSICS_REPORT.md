# REALDRIVE — Off-Road Vehicle Physics & Boundary Dynamics

## 1. Executive Summary

This report documents the vehicle dynamics model implemented in `com.example.physics.VehiclePhysics` to handle off-road driving, shoulder transitions, asymmetric road-edge drag, and boundary containment.

The model ensures that leaving the road penalizes traction and momentum naturally without artificial barrier walls or jarring camera resets.

---

## 2. Core Physics Equations & Mechanics

### 2.1 Differential Shoulder Yaw Torque (Asymmetric Drag Pull)
When a driver lets their outside wheels drop onto a soft road shoulder or grass while the inside wheels remain on asphalt, the drag difference across the vehicle track creates an authentic rotational moment:

$$\Delta_{\text{drag}} = \frac{C_{\text{drag, Right}} - C_{\text{drag, Left}}}{2.0}$$

The resulting differential yaw torque is applied directly to the chassis angular velocity:
$$\tau_{\text{shoulder}} = \Delta_{\text{drag}} \cdot \text{clamp}(v / 15.0, 0.0, 1.0) \cdot 0.32$$
$$\omega_{t+dt} = \omega_t + \tau_{\text{shoulder}} \cdot dt$$

**Behavioral Result:** 
If the right wheels drop into gravel or grass while traveling at 80 km/h, the vehicle experiences a natural tug to the right. The driver must actively apply opposite steering lock to maintain control, replicating real-world driver feedback when clipping a verge.

---

### 2.2 Dynamic Rolling Resistance & Drag Multiplier
Standard aerodynamic drag is supplemented by the 4-wheel blended terrain rolling drag multiplier:

$$F_{\text{drag, total}} = 0.5 \cdot \rho \cdot C_d \cdot A \cdot v^2 + M_{\text{vehicle}} \cdot g \cdot C_{rr0} \cdot \bar{C}_{\text{drag}}$$

Where:
- $\bar{C}_{\text{drag}} \in [1.0, 4.2]$
- On pure asphalt: $\bar{C}_{\text{drag}} = 1.0$, allowing uninhibited high-speed cruising.
- In mud/sand: $\bar{C}_{\text{drag}} \ge 3.8$, increasing rolling drag by up to 320%, causing the vehicle to shed speed rapidly as soon as throttle is released.

---

### 2.3 Off-Road Top Speed Governors & Drive Force Attenuation
Vehicles operating off-road cannot achieve highway velocities regardless of horsepower. 

The physics engine computes a dynamic terminal velocity ceiling $V_{\text{max, offroad}}$ based on vehicle category and wheel count off-road:

$$\text{Offroad Severity} = \frac{N_{\text{offroad wheels}}}{4.0}$$

1. **Base Speed Cap:**
   - Hypercar / Low Sports: $11.5 \text{ m/s}$ (~$41 \text{ km/h}$)
   - Muscle / Luxury Sedan: $13.5 \text{ m/s}$ (~$48 \text{ km/h}$)
   - Daily Driver / Hatchback: $15.5 \text{ m/s}$ (~$55 \text{ km/h}$)
   - Off-Road Truck / Baja Buggy / Rally STI: $29.0 \text{ m/s}$ (~$104 \text{ km/h}$)

2. **Drivetrain Power Attenuation:**
   When traveling off-road at velocity $v$, available forward drive force is scaled by:
   $$\eta_{\text{power}} = \max\left(0.18, 1.0 - \left(\frac{v}{V_{\text{max, offroad}}}\right)^2\right)$$
   $$F_{\text{drive, applied}} = F_{\text{engine}} \cdot \eta_{\text{power}}$$

When exceeding the surface ceiling, drive force drops to near zero and extra damping force is applied, preventing supercars from speeding through wilderness terrain.

---

## 3. Vehicle Category Behavior Profiles

| Category / Spec | Off-Road Capability | Speed Ceiling (Off-Road) | Rolling Resistance Tolerance | Handling Characteristic |
| :--- | :--- | :--- | :--- | :--- |
| **Hypercar** (e.g. *Apex Veloce*, *Zenith GT*) | Extreme Low | 40 – 45 km/h | High Drag (+300%) | Wheels spin uncontrollably; low ground clearance bottoms out; struggles on grass |
| **Sports Coupe** (e.g. *Hornet R-Spec*) | Low | 50 – 58 km/h | Medium-High Drag (+250%) | Prone to severe snap-oversteer when entering gravel; sluggish acceleration |
| **Daily Driver** (e.g. *Solio Hatch*) | Moderate | 55 – 65 km/h | Medium Drag (+180%) | Stable understeer; slow crawl through mud |
| **Muscle Car** (e.g. *Titan V8*) | Low-Moderate | 48 – 55 km/h | High Drag (+280%) | Immediate burnout and loss of rear traction on dirt |
| **Baja Buggy / Rally STI** | Maximum | 100 – 115 km/h | Low Drag (+50%) | High suspension travel; knobby tires maintain 0.72 grip; nimble dune traversal |

---

## 4. Boundary Hazard & Recovery Systems

### 4.1 Water Immersion Dynamics
- When vehicle elevation drops below sea level ($y < -0.4\text{m}$), water drag acts directly against forward momentum ($F_{\text{water}} = -14000 \cdot v \cdot dt$).
- Engine power is throttled by 85%.
- If submerged beyond $-1.8\text{m}$ (deep ocean/harbor), the engine triggers an automatic emergency recovery: the vehicle is placed safely back onto the centerline of the nearest dry road segment facing forward with zero residual speed.

### 4.2 Void & Abyss Protection
- If an extreme physics collision or flight trajectory ejects the vehicle beyond the world boundary ($|x| > 3500\text{m}$, $|z| > 3500\text{m}$, or $y < -15.0\text{m}$), the system immediately detects the void state and teleports the vehicle to the nearest valid highway segment at the correct ground elevation, preventing infinite falling.
