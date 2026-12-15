#pragma once
#include "chat.h"
#include "common.h"
#include "llama.h"
#include "sampling.h"
#include <cstdint>
#include <memory>
#include <string>
#include <vector>

class LLMInference {
    // llama.cpp-specific types
    llama_context*  _ctx       = nullptr;
    llama_model*    _model     = nullptr;
    common_sampler* _sampler   = nullptr;
    llama_token     _currToken = 0;
    llama_batch*    _batch     = nullptr;

    llama_batch g_batch;

    // sampling parameters retained so sampler can be rebuilt per turn with grammar constraints
    float _minP        = 0.1f;
    float _temperature = 0.8f;

    // container to store system/user/assistant/tool messages in the chat
    std::vector<common_chat_msg> _messages;
    // tool definitions parsed from OpenAI-compatible JSON schemas
    std::vector<common_chat_tool> _tools;
    // compiled chat templates for the loaded model
    common_chat_templates_ptr _chatTemplates;
    // active chat session for rendering prompts, applying grammar, and parsing tool calls
    std::unique_ptr<common_chat_session> _chatSession;
    // raw tokens and text accumulated during the active assistant turn
    common_chat_input _generatedInput;
    // parsed output from the most recently completed assistant turn
    std::vector<common_chat_tool_call> _lastToolCalls;
    std::string                        _lastAssistantContent;
    uint64_t                           _toolCallIdCounter = 0;

    // stores the tokens for the last prompt
    std::vector<llama_token> _promptTokens;
    std::string              _chatTemplate;

    // stores the complete response for the given query
    std::string _response;
    std::string _cacheResponseTokens;
    // whether to cache previous messages in `_messages`
    bool _storeChats = true;
    // tracks whether the current turn has already been finalized into `_messages`
    bool _turnFinalized = true;

    // response generation metrics
    int64_t _responseGenerationTime = 0;
    long    _responseNumTokens      = 0;
    int64_t _timeToFirstToken       = 0;
    // true until the prompt tokens have been decoded (prefill step),
    // used to exclude prompt-processing time from the tokens/sec metric
    bool _isPrefill = false;

    // length of context window consumed during the conversation
    int _nCtxUsed = 0;

    bool _isValidUtf8(const char* response);
    void _rebuildSampler();
    void _finishTurn();

  public:
    void loadModel(const char* modelPath, float minP, float temperature, bool storeChats, long contextSize,
                   const char* chatTemplate, int nThreads, bool useMmap, bool useMlock, int nGpuLayers,
                   bool enableCpuInference);

    std::string benchModel(int pp, int tg, int pl, int nr);

    void addChatMessage(const char* message, const char* role);

    void addToolMessage(const char* content, const char* toolName, const char* toolCallId);

    void setTools(const char* toolsJson);

    void clearTools();

    bool supportsTools() const;

    void clearMessages();

    // returns the response generation speed in tokens/sec (excludes prompt processing)
    float getResponseGenerationSpeed() const;

    // returns the time to first token in seconds
    float getTimeToFirstToken() const;

    int getContextSizeUsed() const;

    // Returns true if Jinja template was used, false if legacy fallback was needed.
    bool startCompletion(const char* query);

    // Starts completion from the existing message history (e.g. after appending a tool result).
    // Returns true if Jinja template was used, false if legacy fallback was needed.
    bool startCompletionFromHistory();

    std::string completionLoop();

    void stopCompletion();

    // Returns a JSON array of tool calls parsed from the last completed assistant turn:
    // [{"id":"...","name":"...","arguments":"..."}]
    std::string getLastToolCallsJson() const;

    // Returns the parsed assistant content (excluding tool call markup) from the last turn.
    std::string getLastAssistantContent() const;

    ~LLMInference();
};
