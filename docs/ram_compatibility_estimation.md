# Pre-Download RAM Compatibility Estimation

Before downloading a multi-gigabyte GGUF model from Hugging Face, SmolChat estimates whether the
model is likely to fit in the device's available memory and displays a **Fits comfortably / Tight
fit / Likely OOM** badge on each GGUF file in [
`ViewHFModelScreen.kt`](../app/src/main/java/io/shubham0204/smollmandroid/ui/screens/model_download/ViewHFModelScreen.kt).

The estimation logic lives in [
`RamCompatibilityEstimator.kt`](../app/src/main/java/io/shubham0204/smollmandroid/ui/screens/model_download/RamCompatibilityEstimator.kt).

## Why a Heuristic Is Needed

Before a `.gguf` file is downloaded, the app only has the file metadata returned by the Hugging Face
Hub tree API (`HFModelTree.HFModelFile.size` in bytes). Architecture-specific GGUF header keys—such
as `n_layer`, `n_embd`, `n_head_kv` (GQA ratio), or exact quantization block layout—are not yet
available.

Because of this, `RamCompatibilityEstimator` uses a lightweight, conservative heuristic based on:

1. **GGUF file size** (`ggufSizeBytes`) — from Hugging Face file metadata.
2. **Configured context length** (`contextSize`) — from the user's `GlobalChatSettings.contextSize`
   (defaults to `2048` tokens, clamped to a minimum of `512`).
3. **Device memory state** (`DeviceRamInfo`) — queried from Android's `ActivityManager.MemoryInfo`:
    * `availMem`: currently free and reclaimable RAM in bytes.
    * `totalMem`: total physical RAM in bytes.

## Memory Estimation Formula

`RamCompatibilityEstimator.estimate(...)` sums three components:

```text
estimatedTotalRequiredBytes =
    ggufSizeBytes
  + estimatedKvCacheBytes
  + estimatedRuntimeOverheadBytes
```

* `ggufSizeBytes`
    * Taken directly as `ggufSizeBytes.coerceAtLeast(0L)`.
    * Even when `llama.cpp` loads a model with `mmap`, active weight pages are faulted into resident
      RAM during inference, so ~1.0× the file size is a realistic baseline for resident weight
      memory.
* `estimatedKvCacheBytes`
    * At a `2048`-token context window (FP16 KV cache default in `llama.cpp`), the KV cache is
      approximated as **8% of the GGUF file size**, clamped between **64 MB** (floor for very small
      135M–360M models) and **512 MB** (cap for heavily quantized or large models with GQA).
    * It then scales **linearly** with `contextSize / 2048.0`, reflecting that KV cache memory grows
      proportionally with context length.
* `estimatedRuntimeOverheadBytes`
    * Accounts for `llama.cpp` / `ggml` compute scratch buffers, intermediate activations, graph
      allocations, and JNI / Android app overhead.
    * Modeled as **15% of the GGUF file size**, with a **200 MB** minimum floor.

## Compatibility Classification Thresholds

`estimatedTotalRequiredBytes` is compared against `deviceRam.availableBytes`
(`ActivityManager.MemoryInfo.availMem`), rather than `totalMem`, because Android's Low Memory Killer
(LMK) terminates processes based on remaining available memory, not total physical RAM.

| Status             | UI Badge             | Condition                                         | Meaning                                                                                                                 |
|--------------------|----------------------|---------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|
| `FITS_COMFORTABLY` | **Fits comfortably** | `required <= 0.70 * availMem`                     | Leaves at least 30% headroom for Android OS, UI, and background processes.                                              |
| `TIGHT_FIT`        | **Tight fit**        | `0.70 * availMem < required <= 0.90 * availMem`   | May load and run, but is close to the LMK threshold; closing background apps or reducing context length is recommended. |
| `LIKELY_OOM`       | **Likely OOM**       | `required > 0.90 * availMem` (or `availMem <= 0`) | Very likely to fail to load or trigger an out-of-memory kill.                                                           |

> [!NOTE]
> Tapping a **Tight fit** or **Likely OOM** file still allows the user to download it, but prepends
a warning with the estimated RAM requirement and currently available RAM in the download
confirmation dialog.
