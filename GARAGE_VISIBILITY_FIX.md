# Garage 3D Car Model Visibility & Showroom Architecture Fix

## Overview
This document details the architectural root causes and comprehensive fixes implemented to resolve vehicle invisibility and excessive darkness in the REALDRIVE garage showroom.

---

## 1. Root Causes Identified
1. **Obstructive UI Layout:** The previous garage UI rendered a wide opaque bottom drawer (`500.dp`) that overlaid the center of the viewport, obscuring the 3D car model.
2. **Insufficient PBR Studio Lighting & Specular Blending:** The garage PBR shader evaluated ambient and direct lighting without considering studio fill lights or opposing softboxes, causing metallic PBR materials (`metallic = 0.85`) to reflect dark ambient values and turn black.
3. **Lack of Dynamic Bounding Box Framing:** The camera distance was fixed regardless of whether a compact hatchback or a long hypercar was loaded, occasionally clipping or distancing the vehicle inappropriately.
4. **GL Context Lifecycle Loss:** Navigating away from the garage and back sometimes destroyed or reset GL textures and vehicle cache states.
5. **Missing Unowned Dealership 3D Previews:** Only owned vehicles in the local garage could be inspected; dealership cars did not preview in 3D prior to purchase.

---

## 2. Engineering Solutions Implemented
- **Unobstructed Landscape Showroom Layout:**
  - Redesigned `GarageScreen.kt` and `GarageDetailPanels.kt` into a 3-zone landscape split:
    - **Left Rail (`204.dp`):** Showroom modes and categorized vehicle filters.
    - **Center Stage (`weight(1f)`):** Completely unobstructed interactive 3D turntable, floating top environment picker, and floating bottom camera preset/zoom/spin controls.
    - **Right Rail (`276.dp`):** Scrollable vehicle specs, performance radar, and pinned bottom CTA action footer.
    - **Bottom Carousel (`82.dp`):** Horizontally scrolling vehicle cards with Prev/Next buttons supporting both owned and unowned dealership cars.
- **Enhanced Studio PBR Lighting & Shaders (`RealDriveRenderer.kt`, `ShaderProgram.kt`):**
  - Added `uStudioFill` uniform and opposing studio fill/softbox specular rim lighting.
  - Set hemispheric ambient lighting (`0.58 + 0.30 * (1.0 - metallic)`) so metallic and matte automotive paint shines brilliantly under all showroom environments.
- **Dynamic Bounding Box Framing & Camera Presets:**
  - `GlbGpuLoader` computes precise `minBounds` and `maxBounds` (`boundWidth`, `boundHeight`, `boundLength`) for all 21 vehicle GLBs.
  - Renderer calculates auto-framing distance based on bounding dimensions.
  - Implemented 5 camera presets (`3/4 View`, `Front`, `Rear`, `Side`, `Interior`) and 5 selectable showroom environments (`Luxury Indoor Showroom`, `Glass Automotive Pavilion`, `Motorsport Workshop`, `Underground Garage`, `Outdoor Automotive Display`).
- **Asset Loading & Error Fallback UI:**
  - Added async loading spinner and explicit Error + Retry banner if any asset fails to load.
