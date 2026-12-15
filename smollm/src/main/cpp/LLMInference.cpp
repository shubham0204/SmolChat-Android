#include "LLMInference.h"
#include <android/log.h>
#include <cstring>
#include <iomanip>
#include <iostream>

#define TAG "[SmolLMAndroid-Cpp]"
#define LOGi(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGe(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

void
LLMInference::loadModel(const char* model_path, float minP, float temperature, bool storeChats, long contextSize,
                        const char* chatTemplate, int nThreads, bool useMmap, bool useMlock, int nGpuLayers,
                        bool enableCpuInference) {
    LOGi("loading model with"
         "\n\tmodel_path = %s"
         "\n\tminP = %f"
         "\n\ttemperature = %f"
         "\n\tstoreChats = %d"
         "\n\tcontextSize = %li"
         "\n\tchatTemplate = %s"
         "\n\tnThreads = %d"
         "\n\tuseMmap = %d"
         "\n\tuseMlock = %d"
         "\n\tnGpuLayers = %d"
         "\n\tenableCpuInference = %d",
         model_path, minP, temperature, storeChats, contextSize, chatTemplate, nThreads, useMmap, useMlock, nGpuLayers,
         enableCpuInference);

    // load dynamic backends
    ggml_backend_load_all();

    // create an instance of llama_model
    llama_model_params model_params     = llama_model_default_params();
    ggml_backend_dev_t cpuOnlyDevices[] = {
        ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_CPU),
        nullptr,
    };
    if (enableCpuInference) {
        model_params.n_gpu_layers = 0;
        model_params.devices      = cpuOnlyDevices;
    } else {
        model_params.n_gpu_layers = nGpuLayers;
    }
    if (useMmap && useMlock) {
        model_params.load_mode = LLAMA_LOAD_MODE_MMAP_MLOCK;
    } else if (useMmap) {
        model_params.load_mode = LLAMA_LOAD_MODE_MMAP;
    } else if (useMlock) {
        model_params.load_mode = LLAMA_LOAD_MODE_MLOCK;
    } else {
        model_params.load_mode = LLAMA_LOAD_MODE_NONE;
    }
    _model = llama_model_load_from_file(model_path, model_params);
    if (!_model) {
        LOGe("failed to load model from %s", model_path);
        throw std::runtime_error("loadModel() failed");
    }

    // create an instance of llama_context
    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = contextSize;
    ctx_params.n_batch = contextSize;
    ctx_params.n_threads = nThreads;
    ctx_params.no_perf = true; // disable performance metrics
    if (enableCpuInference) {
        ctx_params.op_offload  = false;
        ctx_params.offload_kqv = false;
    }
    _ctx = llama_init_from_model(_model, ctx_params);
    if (!_ctx) {
        LOGe("llama_new_context_with_model() returned null)");
        throw std::runtime_error("llama_new_context_with_model() returned null");
    }

    // save sampling params and build sampler
    _minP        = minP;
    _temperature = temperature;

    _messages.clear();
    _tools.clear();
    _lastToolCalls.clear();
    _lastAssistantContent.clear();
    _chatSession.reset();
    _generatedInput = {};
    _turnFinalized  = true;

    if (chatTemplate == nullptr) {
        const char* modelTmpl = llama_model_chat_template(_model, nullptr);
        _chatTemplate         = modelTmpl ? modelTmpl : "";
    } else {
        _chatTemplate = chatTemplate;
    }
    _chatTemplates    = common_chat_templates_init(_model, _chatTemplate);
    this->_storeChats = storeChats;

    _rebuildSampler();
}

void
LLMInference::_rebuildSampler() {
    if (_sampler) {
        common_sampler_free(_sampler);
        _sampler = nullptr;
    }
    if (!_model) {
        return;
    }

    common_params_sampling samplingParams;
    samplingParams.seed     = LLAMA_DEFAULT_SEED;
    samplingParams.no_perf  = true;
    samplingParams.top_k    = 0;
    samplingParams.top_p    = 1.0f;
    samplingParams.typ_p    = 1.0f;
    samplingParams.min_p    = (_minP >= 0.01f) ? _minP : 0.0f;
    samplingParams.min_keep = (_minP >= 0.01f) ? 1 : 0;
    samplingParams.temp     = _temperature;
    samplingParams.samplers = {
        COMMON_SAMPLER_TYPE_MIN_P,
        COMMON_SAMPLER_TYPE_TEMPERATURE,
    };

    if (_chatSession && _chatSession->has_template()) {
        _chatSession->apply_sampling(samplingParams);
    }

    _sampler = common_sampler_init(_model, samplingParams);
    if (!_sampler) {
        LOGe("common_sampler_init failed with grammar; falling back without grammar");
        samplingParams.grammar      = {};
        samplingParams.grammar_lazy = false;
        samplingParams.grammar_triggers.clear();
        samplingParams.preserved_tokens.clear();
        _sampler = common_sampler_init(_model, samplingParams);
        if (!_sampler) {
            throw std::runtime_error("common_sampler_init() failed");
        }
    }
}

void
LLMInference::addChatMessage(const char* message, const char* role) {
    common_chat_msg msg;
    msg.role    = role ? role : "";
    msg.content = message ? message : "";
    _messages.push_back(std::move(msg));
}

void
LLMInference::addToolMessage(const char* content, const char* toolName, const char* toolCallId) {
    common_chat_msg msg;
    msg.role         = "tool";
    msg.content      = content ? content : "";
    msg.tool_name    = toolName ? toolName : "";
    msg.tool_call_id = toolCallId ? toolCallId : "";
    _messages.push_back(std::move(msg));
}

void
LLMInference::clearMessages() {
    _messages.clear();
    _response.clear();
    _cacheResponseTokens.clear();
    _lastToolCalls.clear();
    _lastAssistantContent.clear();
    _chatSession.reset();
    _generatedInput = {};
    _turnFinalized  = true;
    if (_ctx) {
        llama_memory_clear(llama_get_memory(_ctx), false);
    }
}

float
LLMInference::getResponseGenerationSpeed() const {
    if (_responseNumTokens == 0 || _responseGenerationTime <= 0) {
        return 0.0f;
    }
    return (float)_responseNumTokens / ((float)_responseGenerationTime / 1e6f);
}

float
LLMInference::getTimeToFirstToken() const {
    if (_timeToFirstToken <= 0) {
        return 0.0f;
    }
    return (float)_timeToFirstToken / 1e6f;
}

int
LLMInference::getContextSizeUsed() const {
    return _nCtxUsed;
}

bool
LLMInference::startCompletion(const char* query) {
    if (query != nullptr) {
        addChatMessage(query, "user");
    }
    return startCompletionFromHistory();
}

bool
LLMInference::startCompletionFromHistory() {
    llama_memory_clear(llama_get_memory(_ctx), false);
    _cacheResponseTokens.clear();
    _response.clear();
    _generatedInput = {};
    _lastToolCalls.clear();
    _lastAssistantContent.clear();
    _turnFinalized = false;

    _responseGenerationTime = 0;
    _responseNumTokens      = 0;
    _timeToFirstToken       = 0;
    _isPrefill              = true;

    common_chat_templates_inputs inputs;
    inputs.messages  = _messages;
    inputs.use_jinja = true;
    if (!_tools.empty()) {
        inputs.tools       = _tools;
        inputs.tool_choice = COMMON_CHAT_TOOL_CHOICE_AUTO;
    } else {
        // Define empty tools in Jinja context to prevent "tojson on Undefined" errors.
        inputs.chat_template_kwargs["tools"] = "[]";
    }

    const llama_vocab* vocab     = llama_model_get_vocab(_model);
    bool               usedJinja = true;
    try {
        _chatSession = std::make_unique<common_chat_session>(_chatTemplates.get(), vocab, inputs);
    } catch (const std::exception& e) {
        LOGe("Jinja template failed: %s — retrying with legacy renderer", e.what());
        inputs.use_jinja = false;
        inputs.tools.clear();
        inputs.chat_template_kwargs.clear();
        _chatSession = std::make_unique<common_chat_session>(_chatTemplates.get(), vocab, inputs);
        usedJinja    = false;
    }

    // Rebuild sampler so any tool-call grammar/triggers from `_chatSession` are applied.
    _rebuildSampler();

    const std::string prompt = _chatSession->prompt().str();
    _promptTokens            = common_tokenize(vocab, prompt, true, true);

    // create a llama_batch containing a single sequence
    // see llama_batch_init for more details
    delete _batch;
    _batch           = new llama_batch();
    _batch->token    = _promptTokens.data();
    _batch->n_tokens = _promptTokens.size();

    return usedJinja;
}

// taken from:
// https://github.com/ggerganov/llama.cpp/blob/master/examples/llama.android/llama/src/main/cpp/llama-android.cpp#L38
bool
LLMInference::_isValidUtf8(const char* response) {
    if (!response) {
        return true;
    }
    const unsigned char* bytes = (const unsigned char*)response;
    int                  num;
    while (*bytes != 0x00) {
        if ((*bytes & 0x80) == 0x00) {
            // U+0000 to U+007F
            num = 1;
        } else if ((*bytes & 0xE0) == 0xC0) {
            // U+0080 to U+07FF
            num = 2;
        } else if ((*bytes & 0xF0) == 0xE0) {
            // U+0800 to U+FFFF
            num = 3;
        } else if ((*bytes & 0xF8) == 0xF0) {
            // U+10000 to U+10FFFF
            num = 4;
        } else {
            return false;
        }

        bytes += 1;
        for (int i = 1; i < num; ++i) {
            if ((*bytes & 0xC0) != 0x80) {
                return false;
            }
            bytes += 1;
        }
    }
    return true;
}

std::string
LLMInference::completionLoop() {
    // check if the length of the inputs to the model
    // have exceeded the context size of the model
    uint32_t contextSize = llama_n_ctx(_ctx);
    _nCtxUsed            = llama_memory_seq_pos_max(llama_get_memory(_ctx), 0) + 1;
    if (_nCtxUsed + _batch->n_tokens > contextSize) {
        throw std::runtime_error("context size reached");
    }

    auto start = ggml_time_us();
    // run the model
    if (llama_decode(_ctx, *_batch) < 0) {
        throw std::runtime_error("llama_decode() failed");
    }

    // sample a token
    _currToken = common_sampler_sample(_sampler, _ctx, -1);
    common_sampler_accept(_sampler, _currToken, true);
    auto end = ggml_time_us();

    // the first decode processes the entire prompt (prefill), so its time is
    // excluded from the generation speed metric; only subsequent single-token
    // decode steps are counted towards tokens/sec
    if (_isPrefill) {
        _isPrefill        = false;
        _timeToFirstToken = (end - start);
    } else {
        _responseGenerationTime += (end - start);
        _responseNumTokens += 1;
    }

    // check if the sampled token is an EOG (end of generation token)
    if (llama_vocab_is_eog(llama_model_get_vocab(_model), _currToken)) {
        _finishTurn();
        return "[EOG]";
    }
    // convert the integer token to its corresponding word-piece
    std::string piece = common_token_to_piece(_ctx, _currToken, true);
    _generatedInput.append(piece, _currToken);
    _cacheResponseTokens += piece;

    // re-init the batch with the newly predicted token
    // key, value pairs of all previous tokens have been cached
    // in the KV cache
    _batch->token    = &_currToken;
    _batch->n_tokens = 1;

    if (_isValidUtf8(_cacheResponseTokens.c_str())) {
        _response += _cacheResponseTokens;
        std::string valid_utf8_piece = _cacheResponseTokens;
        _cacheResponseTokens.clear();

        if (_chatSession) {
            for (const std::string& stop : _chatSession->additional_stops()) {
                if (!stop.empty() && _response.size() >= stop.size()
                    && _response.compare(_response.size() - stop.size(), stop.size(), stop) == 0) {
                    _finishTurn();
                    return "[EOG]";
                }
            }
        }
        return valid_utf8_piece;
    }

    return "";
}

void
LLMInference::_finishTurn() {
    if (_turnFinalized) {
        return;
    }
    _turnFinalized = true;

    if (_chatSession && _chatSession->has_template()) {
        try {
            common_chat_msg parsed = _chatSession->finish(_generatedInput);
            if (parsed.role.empty()) {
                parsed.role = "assistant";
            }
            std::vector<std::string> idsCache;
            parsed.set_tool_call_ids(idsCache, [this]() { return "call_" + std::to_string(++_toolCallIdCounter); });
            _lastToolCalls        = parsed.tool_calls;
            _lastAssistantContent = parsed.content;
            if (_storeChats && !parsed.empty()) {
                _messages.push_back(std::move(parsed));
            }
        } catch (const std::exception& e) {
            LOGe("Failed to parse assistant turn: %s", e.what());
            _lastToolCalls.clear();
            _lastAssistantContent = _response;
            if (_storeChats && !_response.empty()) {
                addChatMessage(_response.c_str(), "assistant");
            }
        }
    } else {
        _lastToolCalls.clear();
        _lastAssistantContent = _response;
        if (_storeChats && !_response.empty()) {
            addChatMessage(_response.c_str(), "assistant");
        }
    }

    _response.clear();
    _cacheResponseTokens.clear();
    _generatedInput = {};
    _chatSession.reset();
}

void
LLMInference::stopCompletion() {
    if (!_turnFinalized) {
        _finishTurn();
    }
    _response.clear();
    _cacheResponseTokens.clear();
}

std::string
LLMInference::getLastToolCallsJson() const {
    common_json arr = common_json::array();
    for (const common_chat_tool_call& tc : _lastToolCalls) {
        arr.push_back(common_json::object({
            { "id", tc.id },
            { "name", tc.name },
            { "arguments", tc.arguments },
        }));
    }
    return arr.dump_safe();
}

std::string
LLMInference::getLastAssistantContent() const {
    return _lastAssistantContent;
}

LLMInference::~LLMInference() {
    _chatSession.reset();
    _chatTemplates.reset();
    _messages.clear();
    _tools.clear();
    if (_sampler) {
        common_sampler_free(_sampler);
        _sampler = nullptr;
    }
    delete _batch;
    if (_ctx) {
        llama_free(_ctx);
        _ctx = nullptr;
    }
    if (_model) {
        llama_model_free(_model);
        _model = nullptr;
    }
}

std::string
LLMInference::benchModel(int pp, int tg, int pl, int nr) {
    llama_batch_ext* batch  = llama_batch_ext_init(this->_ctx);
    auto             pp_avg = 0.0;
    auto             tg_avg = 0.0;
    auto             pp_std = 0.0;
    auto             tg_std = 0.0;

    const uint32_t n_ctx = llama_n_ctx(this->_ctx);
    LOGi("n_ctx = %d", n_ctx);

    int i, j;
    int nri;
    for (nri = 0; nri < nr; nri++) {
        LOGi("Benchmark prompt processing (pp = %d)", pp);

        llama_batch_ext_clear(batch);

        const int n_tokens = pp;
        for (i = 0; i < n_tokens; i++) {
            const int32_t   idx = llama_batch_ext_add_token(batch, 0, 1);
            const llama_pos pos = i;
            llama_batch_ext_set_pos(batch, idx, &pos);
        }

        llama_batch_ext_set_output_logits(batch, n_tokens - 1, true);
        llama_memory_clear(llama_get_memory(this->_ctx), false);

        const auto t_pp_start = ggml_time_us();
        if (llama_process(this->_ctx, LLAMA_PROCESS_TYPE_DECODE, batch) != 0) {
            LOGe("llama_decode() failed during prompt processing");
        }
        const auto t_pp_end = ggml_time_us();

        // bench text generation

        LOGi("Benchmark text generation (tg = %d)", tg);

        llama_memory_clear(llama_get_memory(this->_ctx), false);
        const auto t_tg_start = ggml_time_us();
        for (i = 0; i < tg; i++) {
            llama_batch_ext_clear(batch);
            for (j = 0; j < pl; j++) {
                const int32_t   idx = llama_batch_ext_add_token(batch, j, 0);
                const llama_pos pos = i;
                llama_batch_ext_set_pos(batch, idx, &pos);
                llama_batch_ext_set_output_logits(batch, idx, true);
            }

            if (llama_process(this->_ctx, LLAMA_PROCESS_TYPE_DECODE, batch) != 0) {
                LOGe("llama_decode() failed during text generation");
            }
        }
        const auto t_tg_end = ggml_time_us();

        llama_memory_clear(llama_get_memory(this->_ctx), false);

        const auto t_pp = double(t_pp_end - t_pp_start) / 1000000.0;
        const auto t_tg = double(t_tg_end - t_tg_start) / 1000000.0;

        const auto speed_pp = double(pp) / t_pp;
        const auto speed_tg = double(pl * tg) / t_tg;

        pp_avg += speed_pp;
        tg_avg += speed_tg;

        pp_std += speed_pp * speed_pp;
        tg_std += speed_tg * speed_tg;

        LOGi("pp %f t/s, tg %f t/s", speed_pp, speed_tg);
    }

    llama_batch_ext_free(batch);

    pp_avg /= double(nr);
    tg_avg /= double(nr);

    if (nr > 1) {
        pp_std = sqrt(pp_std / double(nr - 1) - pp_avg * pp_avg * double(nr) / double(nr - 1));
        tg_std = sqrt(tg_std / double(nr - 1) - tg_avg * tg_avg * double(nr) / double(nr - 1));
    } else {
        pp_std = 0;
        tg_std = 0;
    }

    char model_desc[128];
    llama_model_desc(this->_model, model_desc, sizeof(model_desc));

    const auto model_size     = double(llama_model_size(this->_model)) / 1024.0 / 1024.0 / 1024.0;
    const auto model_n_params = double(llama_model_n_params(this->_model)) / 1e9;

    std::vector<std::string> backends;
    for (size_t i = 0; i < ggml_backend_reg_count(); i++) {
        auto*       reg  = ggml_backend_reg_get(i);
        std::string name = ggml_backend_reg_name(reg);
        if (name != "CPU") {
            backends.push_back(ggml_backend_reg_name(reg));
        }
    }
    std::ostringstream str;
    for (size_t i = 0; i < backends.size(); i++) {
        str << backends[i];
        if (i < backends.size() - 1) {
            str << ",";
        }
    }
    const auto backend = str.str();

    std::stringstream result;
    result << std::setprecision(3);
    result << "| model | size | params | backend | test | t/s |\n";
    result << "| --- | --- | --- | --- | --- | --- |\n";
    result << "| " << model_desc << " | " << model_size << "GiB | " << model_n_params << "B | " << backend << " | pp "
           << pp << " | " << pp_avg << " ± " << pp_std << " |\n";
    result << "| " << model_desc << " | " << model_size << "GiB | " << model_n_params << "B | " << backend << " | tg "
           << tg << " | " << tg_avg << " ± " << tg_std << " |\n";
    return result.str();
}

// ---------------- Tool Calling --------------------------------------------------

void
LLMInference::setTools(const char* toolsJson) {
    if (toolsJson == nullptr || toolsJson[0] == '\0') {
        _tools.clear();
        return;
    }
    common_json parsed = common_json::parse(toolsJson);
    if (parsed.is_array() && parsed.empty()) {
        _tools.clear();
        return;
    }
    _tools = common_chat_tools_parse_oaicompat(parsed);
    LOGi("Configured %zu tools", _tools.size());
}

void
LLMInference::clearTools() {
    _tools.clear();
}

bool
LLMInference::supportsTools() const {
    if (!_chatTemplates) {
        return false;
    }
    try {
        // caps (defined in caps.h) indicates if the chat template (i.e. the LLM model) supports
        // tool calling, tuning reasoning effort and other features.
        const auto caps = common_chat_templates_get_caps(_chatTemplates.get());
        return caps.value("supports_tools", false) && caps.value("supports_tool_calls", false);
    } catch (const std::exception& e) {
        LOGe("supportsTools() failed: %s", e.what());
        return false;
    }
}