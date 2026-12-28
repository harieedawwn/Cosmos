# 0011. The preview lives through edits

- Status: Accepted
- Date: 2026-12-28

## Context
Every edit built a new Media3 composition: 150 ms of waiting, then new shaders and every decoder closed and opened again (about 60 ms each). Every cut opened a decoder inside the draw that needed it. On the user's phone edits came late and playing stuttered at cuts.

## Decision
Media3 stays the player, the clock and the sound. Around it:

- The compositor draws from `LiveTimeline`. An edit swaps the timeline there between two pictures.
- `CompositionPlan` says what the player itself would play. Only when that differs is a composition built, after a second of quiet or on Play (`QuietTask`). The halves of a split clip count as one sound.
- One `LayerCompositor` serves all compositions of a size and rate. Media3 1.11.1 keeps its video graph over `setComposition`, and its shader programs while the effects are equal, so shaders and decoders live on.
- `DecoderPool` gives decoders to files, not clips; `ComingUp` says which clips need one within a second. Opening and releasing happen on a thread of their own.
- While playing, `VideoFrameSource` doesn't wait: a late clip shows its newest frame.

## Consequences
- Another size (the preview's ladder) or frame rate still takes a new compositor, and opens everything again.
- A volume change is heard up to a second later than it is made while playing.
- The export takes none of this: one decoder per active clip, and it waits for every frame.
- A reversed clip whose copy isn't made yet still waits for its frames.
