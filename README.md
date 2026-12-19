# Voxy

A fork of [MCRcortex/voxy](https://github.com/MCRcortex/voxy) for Minecraft 26.2.

## Changes from upstream

- Adds a native Vulkan renderer that uses Minecraft's Vulkan device and command stream.
- Supports Vulkan on macOS through MoltenVK (preserves the existing OpenGL fallback).
- Runs alongside Iris 1.12+ without applying shader packs to LoD terrain.
- Prevents pending Vulkan readbacks from running after their consumers shut down.
- Bounds GPU-generated draw commands to their allocated buffer regions.
- Prevents partial-height block faces from incorrectly occluding adjacent terrain.
- Uses a closer LoD near plane for spectator and substituted camera views.
- Corrects clear-glass mipmapping and prevents translucent LoD face overlap.
- Retries blocked geometry uploads and triggers cleanup when fragmentation prevents allocation.
- Preserves dirty section data for retry after failed storage writes.
- Keeps uniform LoD sections compact until per-voxel storage is required.
- Migrates from RocksDB to concurrent LMDB storage by default for LoD databases.
- Automatically upgrades older LMDB databases while preserving the originals.
- Batches durable LoD saves on a dedicated worker, leaving terrain workers available.
- Adds server name and proxy aliasing for stable shared storage of LoDs.
- Renders beacon beams in Voxy's distant terrain.
- Adds keybinds that pause chunk ingest or rendering until you disconnect.
- Draws glass and other non-fluid translucent LoD faces from the front only, as vanilla does.
- Connects LoD textures as Continuity does for normal chunks.
- Builds every push as a 90-day artifact and retains the [latest successful build](https://github.com/EvModder/voxy/releases/download/latest-build/voxy-latest.jar).

Voxy generates `.voxy/server_aliases.json` on first use.<br>
Legacy RocksDB and SQLiteShared saves migrate to LMDB automatically.

Build with `./gradlew build`
