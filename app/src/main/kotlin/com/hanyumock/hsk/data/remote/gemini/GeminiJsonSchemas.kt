package com.hanyumock.hsk.data.remote.gemini

/**
 * Per-part responseJsonSchema templates for Gemini Structured Outputs.
 * Each schema is kept flat per part to stay within FSM complexity limits.
 */
object GeminiJsonSchemas {
    private fun vocabularySchema(min: Int, max: Int): String = """
        {
          "type": "array",
          "minItems": $min,
          "maxItems": $max,
          "items": {
            "type": "object",
            "additionalProperties": false,
            "required": ["word", "pinyin", "meaningJa"],
            "properties": {
              "word": { "type": "string" },
              "pinyin": { "type": "string" },
              "meaningJa": { "type": "string" }
            }
          }
        }
    """.trimIndent()

    private fun graphicSchema(): String = """
        {
          "type": ["object", "null"],
          "additionalProperties": false,
          "required": ["graphicType", "title", "subtitle", "headers", "rows", "footnote"],
          "properties": {
            "graphicType": { "type": "string", "enum": ["TABLE", "SCHEDULE", "PRICE_LIST", "NOTICE_BOARD"] },
            "title": { "type": "string" },
            "subtitle": { "type": "string" },
            "headers": { "type": "array", "items": { "type": "string" } },
            "rows": { "type": "array", "items": { "type": "array", "items": { "type": "string" } } },
            "footnote": { "type": "string" }
          }
        }
    """.trimIndent()

    private fun audioSetQuestionSchema(optionCount: Int): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["questionCategory", "question", "questionPinyin", "questionJa", "options", "correctIndex", "evidenceQuote", "explanationJa"],
          "properties": {
            "questionCategory": {
              "type": "string",
              "enum": ["MAIN_TOPIC", "DETAIL", "REASON", "EXAMPLE_PURPOSE", "ATTITUDE", "INFERENCE", "INTENTION", "NEXT_ACTION", "GRAPHIC_SYNTHESIS"]
            },
            "question": { "type": "string" },
            "questionPinyin": { "type": "string" },
            "questionJa": { "type": "string" },
            "options": {
              "type": "array",
              "minItems": $optionCount,
              "maxItems": $optionCount,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["label", "text", "pinyin", "translationJa"],
                "properties": {
                  "label": { "type": "string" },
                  "text": { "type": "string" },
                  "pinyin": { "type": "string" },
                  "translationJa": { "type": "string" }
                }
              }
            },
            "correctIndex": { "type": "integer", "minimum": 0, "maximum": ${optionCount - 1} },
            "evidenceQuote": { "type": "string" },
            "explanationJa": { "type": "string" }
          }
        }
    """.trimIndent()

    private fun questionsArray(itemsSchema: String, count: Int): String = """
        {
          "type": "array",
          "minItems": $count,
          "maxItems": $count,
          "items": $itemsSchema
        }
    """.trimIndent()

    fun dialogueBatchSchema(expectedCount: Int, optionCount: Int): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["questions"],
          "properties": {
            "questions": ${questionsArray(dialogueQuestionSchema(optionCount), expectedCount)}
          }
        }
    """.trimIndent()

    private fun dialogueQuestionSchema(optionCount: Int): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["scenario", "prompt", "promptPinyin", "promptJa", "options", "correctIndex", "explanationJa"],
          "properties": {
            "scenario": { "type": "string" },
            "prompt": { "type": "string" },
            "promptPinyin": { "type": "string" },
            "promptJa": { "type": "string" },
            "options": {
              "type": "array",
              "minItems": $optionCount,
              "maxItems": $optionCount,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["label", "text", "pinyin", "translationJa", "distractorTrapType"],
                "properties": {
                  "label": { "type": "string" },
                  "text": { "type": "string" },
                  "pinyin": { "type": "string" },
                  "translationJa": { "type": "string" },
                  "distractorTrapType": { "type": "string" }
                }
              }
            },
            "correctIndex": { "type": "integer", "minimum": 0, "maximum": ${optionCount - 1} },
            "explanationJa": { "type": "string" }
          }
        }
    """.trimIndent()

    fun conversationSetSchema(questionCount: Int = 4): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["topic", "speakers", "turns", "hasGraphic", "graphic", "questions", "vocabulary"],
          "properties": {
            "topic": { "type": "string" },
            "speakers": {
              "type": "array",
              "minItems": 2,
              "maxItems": 2,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["speakerId", "roleName", "gender", "voice"],
                "properties": {
                  "speakerId": { "type": "string", "enum": ["SPEAKER_A", "SPEAKER_B"] },
                  "roleName": { "type": "string" },
                  "gender": { "type": "string", "enum": ["FEMALE", "MALE"] },
                  "voice": { "type": "string", "enum": ["F1", "F2", "M1", "M2"] }
                }
              }
            },
            "turns": {
              "type": "array",
              "minItems": 6,
              "maxItems": 12,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["speakerId", "text", "pinyin", "ttsStyleHint", "translationJa"],
                "properties": {
                  "speakerId": { "type": "string", "enum": ["SPEAKER_A", "SPEAKER_B"] },
                  "text": { "type": "string" },
                  "pinyin": { "type": "string" },
                  "ttsStyleHint": { "type": "string" },
                  "translationJa": { "type": "string" }
                }
              }
            },
            "hasGraphic": { "type": "boolean" },
            "graphic": ${graphicSchema()},
            "questions": ${questionsArray(audioSetQuestionSchema(optionCount = 4), questionCount)},
            "vocabulary": ${vocabularySchema(min = 3, max = 6)}
          }
        }
    """.trimIndent()

    val monologueSetSchema: String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["topic", "speaker", "segments", "hasGraphic", "graphic", "questions", "vocabulary"],
          "properties": {
            "topic": { "type": "string" },
            "speaker": {
              "type": "object",
              "additionalProperties": false,
              "required": ["roleName", "gender", "voice", "speechCategory"],
              "properties": {
                "roleName": { "type": "string" },
                "gender": { "type": "string", "enum": ["FEMALE", "MALE"] },
                "voice": { "type": "string", "enum": ["F1", "F2", "M1", "M2"] },
                "speechCategory": { "type": "string", "enum": ["VOICEMAIL", "ANNOUNCEMENT", "BROADCAST", "TOUR_GUIDE", "MEETING_EXCERPT", "TALK"] }
              }
            },
            "segments": {
              "type": "array",
              "minItems": 3,
              "maxItems": 6,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["text", "pinyin", "ttsStyleHint", "translationJa"],
                "properties": {
                  "text": { "type": "string" },
                  "pinyin": { "type": "string" },
                  "ttsStyleHint": { "type": "string" },
                  "translationJa": { "type": "string" }
                }
              }
            },
            "hasGraphic": { "type": "boolean" },
            "graphic": ${graphicSchema()},
            "questions": ${questionsArray(audioSetQuestionSchema(4), 4)},
            "vocabulary": ${vocabularySchema(min = 3, max = 6)}
          }
        }
    """.trimIndent()

    fun readingFillBatchSchema(expectedCount: Int): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["questions"],
          "properties": {
            "questions": ${questionsArray(readingFillQuestionSchema(), expectedCount)}
          }
        }
    """.trimIndent()

    private fun readingFillQuestionSchema(): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["grammarCategory", "sentenceWithBlank", "translationJa", "options", "correctIndex", "explanationJa", "distractorNotesJa"],
          "properties": {
            "grammarCategory": {
              "type": "string",
              "enum": ["MEASURE_WORD", "ASPECT_PARTICLE", "COMPLEMENT", "BA_CONSTRUCTION", "BEI_CONSTRUCTION", "CONJUNCTION", "ADVERB", "PREPOSITION", "WORD_ORDER", "SYNONYM", "ANTONYM", "IDIOM"]
            },
            "sentenceWithBlank": { "type": "string" },
            "translationJa": { "type": "string" },
            "options": {
              "type": "array",
              "minItems": 4,
              "maxItems": 4,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["label", "text", "pinyin", "partOfSpeech"],
                "properties": {
                  "label": { "type": "string" },
                  "text": { "type": "string" },
                  "pinyin": { "type": "string" },
                  "partOfSpeech": { "type": "string" }
                }
              }
            },
            "correctIndex": { "type": "integer", "minimum": 0, "maximum": 3 },
            "explanationJa": { "type": "string" },
            "distractorNotesJa": { "type": "string" }
          }
        }
    """.trimIndent()

    val readingClozeSetSchema: String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["documentType", "headerLines", "passageWithMarkers", "translationJa", "questions", "vocabulary"],
          "properties": {
            "documentType": { "type": "string", "enum": ["EMAIL", "NOTICE", "ARTICLE", "MESSAGE", "ADVERTISEMENT", "CHAT"] },
            "headerLines": { "type": "array", "items": { "type": "string" } },
            "passageWithMarkers": { "type": "string" },
            "translationJa": { "type": "string" },
            "questions": {
              "type": "array",
              "minItems": 4,
              "maxItems": 4,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["markerNumber", "blankType", "options", "correctIndex", "explanationJa"],
                "properties": {
                  "markerNumber": { "type": "integer", "minimum": 1, "maximum": 4 },
                  "blankType": { "type": "string", "enum": ["VOCABULARY", "GRAMMAR", "CONJUNCTION", "COLLOCATION"] },
                  "options": {
                    "type": "array",
                    "minItems": 4,
                    "maxItems": 4,
                    "items": {
                      "type": "object",
                      "additionalProperties": false,
                      "required": ["label", "text", "pinyin"],
                      "properties": {
                        "label": { "type": "string" },
                        "text": { "type": "string" },
                        "pinyin": { "type": "string" }
                      }
                    }
                  },
                  "correctIndex": { "type": "integer", "minimum": 0, "maximum": 3 },
                  "explanationJa": { "type": "string" }
                }
              }
            },
            "vocabulary": ${vocabularySchema(min = 3, max = 5)}
          }
        }
    """.trimIndent()

    fun readingPassageSchema(passageCount: Int, questionCount: Int): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["passageSetType", "documents", "questions", "vocabulary"],
          "properties": {
            "passageSetType": { "type": "string", "enum": ["SINGLE", "DOUBLE", "TRIPLE"] },
            "documents": {
              "type": "array",
              "minItems": $passageCount,
              "maxItems": $passageCount,
              "items": ${passageDocumentSchema()}
            },
            "questions": ${questionsArray(passageQuestionSchema(passageCount), questionCount)},
            "vocabulary": ${vocabularySchema(min = 3, max = 6)}
          }
        }
    """.trimIndent()

    private fun passageDocumentSchema(): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["docLabel", "docType", "titleOrSubject", "metadataPairs", "bodyText", "tableData", "translationJa"],
          "properties": {
            "docLabel": { "type": "string" },
            "docType": { "type": "string", "enum": ["EMAIL", "CHAT_THREAD", "ARTICLE", "NOTICE", "WEBPAGE", "SCHEDULE_OR_TABLE", "ADVERTISEMENT", "MESSAGE"] },
            "titleOrSubject": { "type": "string" },
            "metadataPairs": {
              "type": "array",
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["key", "value"],
                "properties": { "key": { "type": "string" }, "value": { "type": "string" } }
              }
            },
            "bodyText": { "type": "string" },
            "tableData": {
              "type": ["object", "null"],
              "additionalProperties": false,
              "required": ["headers", "rows"],
              "properties": {
                "headers": { "type": "array", "items": { "type": "string" } },
                "rows": { "type": "array", "items": { "type": "array", "items": { "type": "string" } } }
              }
            },
            "translationJa": { "type": "string" }
          }
        }
    """.trimIndent()

    private fun passageQuestionSchema(passageCount: Int): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["questionType", "question", "questionPinyin", "questionJa", "options", "correctIndex", "evidenceDocIndex", "evidenceQuote", "explanationJa"],
          "properties": {
            "questionType": { "type": "string", "enum": ["DETAIL", "NOT_TRUE", "INFERENCE", "PURPOSE", "SYNONYM_IN_CONTEXT", "SENTENCE_INSERTION", "CROSS_DOCUMENT"] },
            "question": { "type": "string" },
            "questionPinyin": { "type": "string" },
            "questionJa": { "type": "string" },
            "options": {
              "type": "array",
              "minItems": 4,
              "maxItems": 4,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["label", "text", "pinyin", "translationJa"],
                "properties": {
                  "label": { "type": "string" },
                  "text": { "type": "string" },
                  "pinyin": { "type": "string" },
                  "translationJa": { "type": "string" }
                }
              }
            },
            "correctIndex": { "type": "integer", "minimum": 0, "maximum": 3 },
            "evidenceDocIndex": { "type": "integer", "minimum": 0, "maximum": ${passageCount - 1} },
            "evidenceQuote": { "type": "string" },
            "explanationJa": { "type": "string" }
          }
        }
    """.trimIndent()

    val solverCheckSchema: String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["selectedIndex", "isUnambiguous", "reason"],
          "properties": {
            "selectedIndex": { "type": "integer", "minimum": 0, "maximum": 3 },
            "isUnambiguous": { "type": "boolean" },
            "reason": { "type": "string" }
          }
        }
    """.trimIndent()

    /** HSK Reading sentence fill: shared option bank, N blanks, one unused option in 3.0. */
    fun sentenceFillSetSchema(optionCount: Int = 6, blankCount: Int = 5): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["topic", "documentType", "passageWithMarkers", "translationJa", "options", "answers", "vocabulary"],
          "properties": {
            "topic": { "type": "string" },
            "documentType": { "type": "string", "enum": ["ARTICLE", "EMAIL", "NOTICE", "WEBPAGE", "MESSAGE"] },
            "passageWithMarkers": { "type": "string" },
            "translationJa": { "type": "string" },
            "options": {
              "type": "array",
              "minItems": $optionCount,
              "maxItems": $optionCount,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["label", "text", "pinyin"],
                "properties": {
                  "label": { "type": "string" },
                  "text": { "type": "string" },
                  "pinyin": { "type": "string" }
                }
              }
            },
            "answers": {
              "type": "array",
              "minItems": $blankCount,
              "maxItems": $blankCount,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["markerNumber", "correctOptionIndex", "explanationJa"],
                "properties": {
                  "markerNumber": { "type": "integer", "minimum": 1, "maximum": $blankCount },
                  "correctOptionIndex": { "type": "integer", "minimum": 0, "maximum": ${optionCount - 1} },
                  "explanationJa": { "type": "string" }
                }
              }
            },
            "vocabulary": ${vocabularySchema(min = 3, max = 6)}
          }
        }
    """.trimIndent()

    /** HSK 2.0 Reading Part 1: choose the grammatically incorrect sentence. */
    fun readingErrorBatchSchema(count: Int): String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["questions"],
          "properties": {
            "questions": {
              "type": "array",
              "minItems": $count,
              "maxItems": $count,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["options", "correctIndex", "errorType", "explanationJa", "correctedSentence"],
                "properties": {
                  "options": {
                    "type": "array",
                    "minItems": 4,
                    "maxItems": 4,
                    "items": {
                      "type": "object",
                      "additionalProperties": false,
                      "required": ["label", "text"],
                      "properties": {
                        "label": { "type": "string" },
                        "text": { "type": "string" }
                      }
                    }
                  },
                  "correctIndex": { "type": "integer", "minimum": 0, "maximum": 3 },
                  "errorType": { "type": "string" },
                  "explanationJa": { "type": "string" },
                  "correctedSentence": { "type": "string" }
                }
              }
            }
          }
        }
    """.trimIndent()

    /** HSK 2.0 writing summary task. */
    val writingSummaryTaskSchema: String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["sourceText", "sourceTranslationJa", "promptJa", "keyPoints", "referenceAnswer"],
          "properties": {
            "sourceText": { "type": "string" },
            "sourceTranslationJa": { "type": "string" },
            "promptJa": { "type": "string" },
            "keyPoints": {
              "type": "array",
              "minItems": 3,
              "maxItems": 6,
              "items": { "type": "string" }
            },
            "referenceAnswer": { "type": "string" }
          }
        }
    """.trimIndent()

    /** HSK 3.0 Level 6 writing task set (questions 81 and 82). */
    val writingTaskSetSchema: String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["tasks"],
          "properties": {
            "tasks": {
              "type": "array",
              "minItems": 2,
              "maxItems": 2,
              "items": {
                "type": "object",
                "additionalProperties": false,
                "required": ["type", "promptZh", "promptJa", "requirements", "minChars", "keyPoints", "referenceAnswer"],
                "properties": {
                  "type": { "type": "string", "enum": ["PRACTICAL_TEXT", "OPINION_ESSAY"] },
                  "promptZh": { "type": "string" },
                  "promptJa": { "type": "string" },
                  "requirements": {
                    "type": "array",
                    "minItems": 2,
                    "maxItems": 4,
                    "items": { "type": "string" }
                  },
                  "minChars": { "type": "integer", "minimum": 150, "maximum": 300 },
                  "keyPoints": {
                    "type": "array",
                    "minItems": 2,
                    "maxItems": 4,
                    "items": { "type": "string" }
                  },
                  "referenceAnswer": { "type": "string" }
                }
              }
            }
          }
        }
    """.trimIndent()

    /** AI grading result for one writing submission. */
    val writingGradeSchema: String = """
        {
          "type": "object",
          "additionalProperties": false,
          "required": ["score", "feedbackJa", "strengthsJa", "improvementsJa", "correctedText", "modelAnswer"],
          "properties": {
            "score": { "type": "integer", "minimum": 0, "maximum": 100 },
            "feedbackJa": { "type": "string" },
            "strengthsJa": {
              "type": "array",
              "minItems": 1,
              "maxItems": 3,
              "items": { "type": "string" }
            },
            "improvementsJa": {
              "type": "array",
              "minItems": 1,
              "maxItems": 4,
              "items": { "type": "string" }
            },
            "correctedText": { "type": "string" },
            "modelAnswer": { "type": "string" }
          }
        }
    """.trimIndent()
}
