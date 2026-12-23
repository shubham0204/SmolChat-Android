<div align="center">
  <img src="resources/app_icon/icon.png" alt="SmolChat app icon" width="144" />
  <h1>SmolChat</h1>
  <p><strong>On-Device Inference of Small Language Models (SLMs) on Android</strong></p>

  <p>
    <a href="https://github.com/shubham0204/SmolChat-Android/releases/latest">
      <img src="https://img.shields.io/github/v/release/shubham0204/SmolChat-Android?style=flat-square&logo=github&label=Release" alt="Latest Release" />
    </a>
    <a href="https://github.com/shubham0204/SmolChat-Android/releases">
      <img src="https://img.shields.io/github/downloads/shubham0204/SmolChat-Android/total?style=flat-square&logo=github&label=Downloads" alt="GitHub Downloads" />
    </a>
    <a href="https://github.com/shubham0204/SmolChat-Android/actions/workflows/build.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/shubham0204/SmolChat-Android/build.yml?style=flat-square&logo=githubactions&logoColor=white&label=Build" alt="Build Status" />
    </a>
    <a href="LICENSE">
      <img src="https://img.shields.io/github/license/shubham0204/SmolChat-Android?style=flat-square&color=blue" alt="License" />
    </a>
    <a href="https://github.com/shubham0204/SmolChat-Android/stargazers">
      <img src="https://img.shields.io/github/stars/shubham0204/SmolChat-Android?style=flat-square&logo=github" alt="GitHub Stars" />
    </a>
  </p>

  <p>
    <a href="https://play.google.com/store/apps/details?id=io.shubham0204.smollmandroid">
      <img src="https://img.shields.io/badge/Google_Play-Download-34A853?style=flat-square&logo=google-play&logoColor=white" alt="Get it on Google Play" />
    </a>
    <img src="https://img.shields.io/badge/Android-8.0%2B_(API_26)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+ (API 26)" />
    <a href="https://github.com/ggml-org/llama.cpp">
      <img src="https://img.shields.io/badge/Powered_by-llama.cpp-F97316?style=flat-square" alt="Powered by llama.cpp" />
    </a>
    <img src="https://img.shields.io/badge/Inference-CPU_%26_Vulkan_GPU-AC162C?style=flat-square&logo=vulkan&logoColor=white" alt="CPU and Vulkan GPU" />
  </p>
</div>

## Features

### Chat, Speech-to-Text & Benchmarking

Chat with local GGUF models offline with Markdown and syntax-highlighted code blocks, hands-free
on-device speech-to-text, and built-in prompt/generation benchmarking.

<table>
  <tr>
    <td align="center" width="33%">
      <img src="resources/app_screenshots/phone/chat-features/chat-interface.png" width="240" alt="Chat interface with Markdown and syntax-highlighted code blocks" />
      <br />
      <b>Chat Interface</b><br />
      <sub>Markdown & code syntax highlighting</sub>
    </td>
    <td align="center" width="33%">
      <img src="resources/app_screenshots/phone/chat-features/speech-to-text-1.png" width="240" alt="On-device speech-to-text voice input in chat" />
      <br />
      <b>Speech-to-Text</b><br />
      <sub>Offline voice input with live tok/s & TTFT</sub>
    </td>
    <td align="center" width="33%">
      <img src="resources/app_screenshots/phone/chat-features/benchmarking.png" width="240" alt="Model benchmarking screen showing PP and TG tokens per second" />
      <br />
      <b>Model Benchmarking</b><br />
      <sub>Measure prompt processing (PP) & generation (TG)</sub>
    </td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="25%">
      <img src="resources/app_screenshots/phone/chat-features/chat-options.png" width="200" alt="Chat options bottom sheet" />
      <br />
      <b>Chat Options</b><br />
      <sub>Context usage, RAM, import/export</sub>
    </td>
    <td align="center" width="25%">
      <img src="resources/app_screenshots/phone/chat-features/chat-settings-1.png" width="200" alt="Chat settings for system prompt, chat template, min-p, and temperature" />
      <br />
      <b>Prompt & Sampling</b><br />
      <sub>System prompt, template, min-p, temp</sub>
    </td>
    <td align="center" width="25%">
      <img src="resources/app_screenshots/phone/chat-features/chat-settings-2.png" width="200" alt="Inference settings for context size, threads, CPU/Vulkan, mmap, and mlock" />
      <br />
      <b>Inference Engine</b><br />
      <sub>Context, threads, Vulkan GPU, mmap/mlock</sub>
    </td>
    <td align="center" width="25%">
      <img src="resources/app_screenshots/phone/chat-features/speech-to-text-2.png" width="200" alt="Manage offline speech-to-text models" />
      <br />
      <b>STT Model Manager</b><br />
      <sub>Download & switch offline voice models</sub>
    </td>
  </tr>
</table>

### Hugging Face Model Explorer

Search GGUF repositories directly from Hugging Face and inspect quantizations with automatic device
RAM compatibility checks before downloading.

<table>
  <tr>
    <td align="center" width="50%">
      <img src="resources/app_screenshots/phone/hf-model-explorer/2.png" width="240" alt="Browse and search GGUF models from Hugging Face" />
      <br />
      <b>Browse Hugging Face</b><br />
      <sub>Search GGUF models in-app</sub>
    </td>
    <td align="center" width="50%">
      <img src="resources/app_screenshots/phone/hf-model-explorer/1.png" width="240" alt="Model details with GGUF file list and RAM compatibility estimates" />
      <br />
      <b>Model Details & RAM Check</b><br />
      <sub>Inspect quantizations with OOM warnings</sub>
    </td>
  </tr>
</table>

### System-Wide Quick Actions

Select text in any Android app to summarize, explain, rewrite, fix grammar, or run custom
instructions on-device—then replace, copy, share, or continue in chat.

<table>
  <tr>
    <td align="center" width="50%">
      <img src="resources/app_screenshots/phone/quick-actions/1.png" width="240" alt="Quick Actions bottom sheet over selected text" />
      <br />
      <b>Trigger from Any App</b><br />
      <sub>Common actions or custom prompts</sub>
    </td>
    <td align="center" width="50%">
      <img src="resources/app_screenshots/phone/quick-actions/2.png" width="240" alt="Quick Actions generated summary with replace, copy, share, and open in chat buttons" />
      <br />
      <b>Instant On-Device Results</b><br />
      <sub>Replace, copy, share, or open in chat</sub>
    </td>
  </tr>
</table>

### OpenAI-Compatible Local Server & Web Client

Host a local OpenAI-compatible API server on your phone and chat with your on-device models from any
desktop browser over your local network.

<table>
  <tr>
    <td align="center" valign="middle" width="32%">
      <img src="resources/app_screenshots/phone/web-client/1.png" width="220" alt="OpenAI Server settings and endpoints on Android" />
      <br />
      <b>Local OpenAI Server</b><br />
      <sub>LAN/Localhost endpoints, OpenAPI 3.1 & cURL</sub>
    </td>
    <td align="center" valign="middle" width="68%">
      <img src="resources/app_screenshots/phone/web-client/2.png" width="560" alt="SmolChat Web Client running in a desktop browser" />
      <br />
      <b>SmolChat Web Client</b><br />
      <sub>Use your phone's local LLM from a desktop browser</sub>
    </td>
  </tr>
</table>

### Quick Settings Tile

Start or stop SmolChat's Local Server directly from the Android Quick Settings shade with a single
tap.

<table>
  <tr>
    <td align="center" width="50%">
      <img src="resources/app_screenshots/phone/quick-settings-tile/1.png" width="240" alt="Adding the SmolChat Local Server tile in Android Quick Settings" />
      <br />
      <b>Add Quick Settings Tile</b><br />
      <sub>Available in Android's Quick Settings editor</sub>
    </td>
    <td align="center" width="50%">
      <img src="resources/app_screenshots/phone/quick-settings-tile/2.png" width="240" alt="SmolChat Local Server tile in the Quick Settings panel" />
      <br />
      <b>One-Tap Server Toggle</b><br />
      <sub>Control the local server from anywhere</sub>
    </td>
  </tr>
</table>

## Installation

### Google Play

![](https://raw.githubusercontent.com/pioug/google-play-badges/06ccd9252af1501613da2ca28eaffe31307a4e6d/svg/English.svg)

**[Get it on Google Play](https://play.google.com/store/apps/details?id=io.shubham0204.smollmandroid)**

### GitHub

1. Download the latest APK from [GitHub Releases](https://github.com/shubham0204/SmolChat-Android/releases/) and transfer it to your Android device.
2. If your device does not downloading APKs from untrusted sources, search for **how to allow downloading APKs from unknown sources** for your device.

### Obtainium

[Obtainium](https://obtainium.imranr.dev/) allows users to update/download apps directly from their sources, like GitHub or FDroid. 

1. [Download the Obtainium app](https://obtainium.imranr.dev/) by choosing your device architecture or 'Download Universal APK'.
2. From the bottom menu, select '➕Add App'
3. In the text field labelled 'App source URL *', enter the following URL and click 'Add' besides the text field: `https://github.com/shubham0204/SmolChat-Android`
4. SmolChat should now be visible in the 'Apps' screen. You can get notifications about newer releases and download them directly without going to the GitHub repo.

## Project Goals

- Provide a usable user interface to interact with local SLMs (small language models) locally, on-device
- Allow users to add/remove SLMs (GGUF models) and modify their system prompts or inference parameters (temperature, 
  min-p)
- Allow users to create specific-downstream tasks quickly and use SLMs to generate responses
- Simple, easy to understand, extensible codebase

## Architecture

![SmolChat Architecture](docs/architecture.png)

## Setup

1. Clone the repository with its submodule originating from llama.cpp,

```commandline
git clone --depth=1 https://github.com/shubham0204/SmolChat-Android
cd SmolChat-Android
git submodule update --init --recursive
```

2. Android Studio starts building the project automatically. If not, select **Build > Rebuild Project** to start a project build.

3. After a successful project build, [connect an Android device](https://developer.android.com/studio/run/device) to your system. Once connected, the name of the device must be visible in top menu-bar in Android Studio.

## Working

1. The application uses llama.cpp to load and execute GGUF models. As llama.cpp is written in pure C/C++, it is easy 
   to compile on Android-based targets using the [NDK](https://developer.android.com/ndk). 

2. The `smollm` module uses a `llm_inference.cpp` class which interacts with llama.cpp's C-style API to execute the 
   GGUF model and a JNI binding `smollm.cpp`. Check the [C++ source files here](https://github.com/shubham0204/SmolChat-Android/tree/main/smollm/src/main/cpp). On the Kotlin side, the [`SmolLM`](https://github.com/shubham0204/SmolChat-Android/blob/main/smollm/src/main/java/io/shubham0204/smollm/SmolLM.kt) class provides 
   the required methods to interact with the JNI (C++ side) bindings.

3. The `app` module contains the application logic and UI code. Whenever a new chat is opened, the app instantiates 
   the `SmolLM` class and provides it the model file-path which is stored by the [`LLMModel`](https://github.com/shubham0204/SmolChat-Android/blob/main/app/src/main/java/io/shubham0204/smollmandroid/data/DataModels.kt) entity.
   Next, the app adds messages with role `user` and `system` to the chat by retrieving them from the database and
   using `LLMInference::addChatMessage`.

4. For tasks, the messages are not persisted, and we inform to `LLMInference` by passing `_storeChats=false` to
   `LLMInference::loadModel`.

## Technologies

* [ggerganov/llama.cpp](https://github.com/ggerganov/llama.cpp) is a pure C/C++ framework to execute machine learning 
  models on multiple execution backends. It provides a primitive C-style API to interact with LLMs 
  converted to the [GGUF format](https://github.com/ggerganov/ggml/blob/master/docs/gguf.md) native to [ggml](https://github.com/ggerganov/ggml)/llama.cpp. The app uses JNI bindings to interact with a small class `smollm.
  cpp` which uses llama.cpp to load and execute GGUF models.

* [noties/Markwon](https://github.com/noties/Markwon) is a markdown rendering library for Android. The app uses 
  Markwon and [Prism4j](https://github.com/noties/Prism4j) (for code syntax highlighting) to render Markdown responses 
  from the SLMs.

## More On-Device ML Projects

- [shubham0204/Android-Doc-QA](https://github.com/shubham0204/Android-Document-QA): On-device RAG-based question 
  answering from documents
- [shubham0204/OnDevice-Face-Recognition-Android](https://github.com/shubham0204/OnDevice-Face-Recognition-Android): 
  Realtime face recognition with FaceNet, Mediapipe and ObjectBox's vector database
- [shubham0204/FaceRecognition_With_FaceNet_Android](https://github.com/shubham0204/OnDevice-Face-Recognition-Android):
  Realtime face recognition with FaceNet, MLKit
- [shubham0204/CLIP-Android](https://github.com/shubham0204/CLIP-Android): On-device CLIP inference in Android 
  (search images with textual queries)
- [shubham0204/Segment-Anything-Android](https://github.com/shubham0204/Segment-Anything-Android): Execute Meta's 
  SAM model in Android with onnxruntime
- [shubham0204/Depth-Anything-Android](https://github.com/shubham0204/Depth-Anything-Android): Execute the 
  Depth-Anything model in Android with onnxruntime for monocular depth estimation
- [shubham0204/Sentence-Embeddings-Android](https://github.com/shubham0204/Sentence-Embeddings-Android): Generate 
  sentence-embeddings (from models like `all-MiniLM-L6-V2`) in Android

## Future

The following features/tasks are planned for the future releases of the app:

- Assign names to chats automatically (just like ChatGPT and Claude)
- Add a search bar to the navigation drawer to search for messages within chats
- Add a background service which uses BlueTooth/HTTP/WiFi to communicate with a desktop application to send queries 
  from the desktop to the mobile device for inference
- Integrate [Android-Doc-QA](https://github.com/shubham0204/Android-Document-QA) for on-device RAG-based question answering from documents
- Check if llama.cpp can be compiled to use Vulkan for inference on Android devices (and use the mobile GPU)