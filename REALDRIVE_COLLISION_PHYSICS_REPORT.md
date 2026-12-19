# REALDRIVE — Collision Physics & Solid Barrier Report

## 1. Overview

This report documents the collision physics architecture and spatial collider grid integration implemented in REALDRIVE.

---

## 2. Solid-Object Collision System

- **Spatial Indexing (`colliderGrid`):** Buildings, barriers, guardrails, and solid roadside props are indexed into a 64m spatial grid for fast $O(1)$ lookup via `collidersNear(x, z, radius)`.
- **Accurate Box Colliders (`SolidCollider`):** Each obstacle defines half-width, half-depth, height, rotation, and restitution properties.
- **Collision Response:** Vehicles encountering buildings or concrete barriers experience immediate velocity reflection proportional to restitution (`0.16f` to `0.28f`), impact damage calculations, and prevention of tunnelling or clipping through geometry.
