package com.hamgar.soundvibe.data.remote.onlinemusic

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf

/**
 * Trimmed but real InnerTube responses, as captured from the two clients the app impersonates.
 *
 * The shapes are the contract: field names, wrapper nesting, where a video id lives. Both
 * parsers and the repository are pinned against these, so a refactor that walks the tree
 * differently still has to land on the same answers — and a YouTube change that breaks one
 * of them fails here rather than as a blank screen.
 */
internal object YtMusicFixtures {

    /** A WEB_REMIX search: one top-result shelf (ignored), a linked-artist row, an artist
     *  row with no video id (ignored), a row whose channel is plain text, and a repeat of
     *  the first row to prove the dedupe. */
    val searchResponse = """
        {
          "contents": {
            "tabbedSearchResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "contents": [
                          {
                            "musicCardShelfRenderer": {
                              "title": { "runs": [ { "text": "Daft Punk" } ] }
                            }
                          },
                          {
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "dQw4w9WgXcQ" },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Get Lucky (feat. Pharrell Williams)" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": {
                                            "runs": [
                                              { "text": "Canción" },
                                              { "text": " · " },
                                              {
                                                "text": "Daft Punk",
                                                "navigationEndpoint": {
                                                  "browseEndpoint": { "browseId": "UCRr1xG_2WIDs18a6cIiCxeA" }
                                                }
                                              },
                                              { "text": ", " },
                                              {
                                                "text": "Pharrell Williams",
                                                "navigationEndpoint": {
                                                  "browseEndpoint": { "browseId": "UCJw8VyO6e3v6S0327AsgwcQ" }
                                                }
                                              }
                                            ]
                                          }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "1909M reproducciones" } ] }
                                        }
                                      }
                                    ]
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Daft Punk" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Artista" } ] }
                                        }
                                      }
                                    ]
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "abc123xyz_" },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Some Video" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": {
                                            "runs": [
                                              { "text": "Vídeo" },
                                              { "text": " · " },
                                              { "text": "Some Channel" }
                                            ]
                                          }
                                        }
                                      }
                                    ]
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "dQw4w9WgXcQ" },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Get Lucky (feat. Pharrell Williams)" } ] }
                                        }
                                      }
                                    ]
                                  }
                                }
                              ]
                            }
                          }
                        ]
                      }
                    }
                  }
                }
              ]
            }
          }
        }
    """.trimIndent()

    /** An ANDROID player response with both containers on offer. */
    val playerResponse = """
        {
          "playabilityStatus": { "status": "OK" },
          "videoDetails": { "title": "Get Lucky", "lengthSeconds": "370" },
          "streamingData": {
            "adaptiveFormats": [
              {
                "itag": "251",
                "mimeType": "audio/webm; codecs=\"opus\"",
                "averageBitrate": 134492,
                "url": "https://example.com/audio251"
              },
              {
                "itag": "140",
                "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                "averageBitrate": 129512,
                "url": "https://example.com/audio140"
              },
              {
                "itag": "139",
                "mimeType": "audio/mp4; codecs=\"mp4a.40.5\"",
                "averageBitrate": 48823,
                "url": "https://example.com/audio139"
              },
              {
                "itag": "278",
                "mimeType": "video/webm; codecs=\"vp9\"",
                "averageBitrate": 92247,
                "url": "https://example.com/video278"
              }
            ],
            "formats": [
              {
                "itag": "18",
                "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
                "url": "https://example.com/muxed18"
              }
            ]
          }
        }
    """.trimIndent()

    /** Same shape, but the upload offers only Opus — the mp4-first preference's other branch. */
    val playerOpusOnlyResponse = """
        {
          "playabilityStatus": { "status": "OK" },
          "videoDetails": { "title": "Opus Only", "lengthSeconds": "42" },
          "streamingData": {
            "adaptiveFormats": [
              {
                "itag": "249",
                "mimeType": "audio/webm; codecs=\"opus\"",
                "averageBitrate": 51240,
                "url": "https://example.com/audio249"
              },
              {
                "itag": "251",
                "mimeType": "audio/webm; codecs=\"opus\"",
                "averageBitrate": 134492,
                "url": "https://example.com/audio251"
              }
            ]
          }
        }
    """.trimIndent()

    val unplayableResponse = """
        {
          "playabilityStatus": {
            "status": "UNPLAYABLE",
            "reason": "Video unavailable"
          }
        }
    """.trimIndent()

    /** OK status, but every URL behind a signatureCipher the app cannot open. */
    val cipheredResponse = """
        {
          "playabilityStatus": { "status": "OK" },
          "videoDetails": { "title": "Ciphered", "lengthSeconds": "10" },
          "streamingData": {
            "adaptiveFormats": [
              {
                "itag": "140",
                "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                "signatureCipher": "s=abc&sp=sig&url=https%3A%2F%2Fexample.com%2Fenc"
              }
            ]
          }
        }
    """.trimIndent()

    /** What the engine answers for either host, overridable per test. */
    fun client(
        search: String = searchResponse,
        player: String = playerResponse,
    ): HttpClient {
        val engine = MockEngine { request ->
            val body = when (request.url.host) {
                "music.youtube.com" -> search
                "www.youtube.com" -> player
                else -> null
            }
            if (body == null) {
                respond("{}", HttpStatusCode.NotFound, jsonHeaders)
            } else {
                respond(body, HttpStatusCode.OK, jsonHeaders)
            }
        }
        return HttpClient(engine)
    }

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
}
