# REALDRIVE — Environment Performance Report

## 1. Overview

This report evaluates the performance optimizations applied to the rendering and physics pipelines to support device-adaptive quality across low-end, mid-range, and high-end Android hardware.

---

## 2. Performance Strategies

- **Static Geometry Batching:** Environment props and roadside vegetation are compiled into single batched buffers (`propsStaticMesh`).
- **Spatial Broad-Phase Culling:** Physics queries are restricted to nearby spatial grid cells (`collidersNear`), ensuring $O(1)$ scaling regardless of total world prop count.
- **Surface Sync Optimization:** Initial EGL surface presentation is optimized to prevent SurfaceSyncGroup frame timeouts on cold startup.
