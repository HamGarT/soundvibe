package com.hamgar.soundvibe.data.remote.onlinemusic

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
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

    /**
     * A WEB_REMIX search: a top-result card that is the searched artist (name, audience,
     * avatar and channel all live on the card, not on a list row), then a song row with two
     * thumbnails, an artist row with a circular one and no video id, a video row whose
     * channel is plain text, a repeat of the first row to prove the dedupe, an album row and
     * a playlist row (collections — play buttons instead of video ids), and a podcast row
     * nothing can open (dropped). The card artist and the later list artist are the same
     * channel, exactly as YouTube answers an artist-name query — the dedupe keeps the card's
     * row. Labels are English because the request pins `hl=en`.
     */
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
                              "thumbnail": {
                                "musicThumbnailRenderer": {
                                  "thumbnail": {
                                    "thumbnails": [
                                      { "url": "https://lh3.googleusercontent.com/artistCard60.jpg", "width": 60, "height": 60 },
                                      { "url": "https://lh3.googleusercontent.com/artistCard120.jpg", "width": 120, "height": 120 }
                                    ]
                                  },
                                  "thumbnailCrop": "MUSIC_THUMBNAIL_CROP_CIRCLE",
                                  "thumbnailScale": "MUSIC_THUMBNAIL_SCALE_ASPECT_FILL"
                                }
                              },
                              "title": { "runs": [ { "text": "Daft Punk" } ] },
                              "subtitle": {
                                "runs": [
                                  { "text": "Artist" },
                                  { "text": " · " },
                                  { "text": "236M monthly audience" }
                                ]
                              },
                              "onTap": {
                                "browseEndpoint": {
                                  "browseId": "UCRr1xG_2WIDs18a6cIiCxeA",
                                  "browseEndpointContextSupportedConfigs": {
                                    "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_ARTIST" }
                                  }
                                }
                              },
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "dQw4w9WgXcQ" }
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
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://yt3.googleusercontent.com/song60.jpg", "width": 60, "height": 60 },
                                            { "url": "https://yt3.googleusercontent.com/song120.jpg", "width": 120, "height": 120 }
                                          ]
                                        },
                                        "thumbnailCrop": "MUSIC_THUMBNAIL_CROP_UNSPECIFIED"
                                      }
                                    },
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
                                              { "text": "Song" },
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
                                    "navigationEndpoint": {
                                      "browseEndpoint": {
                                        "browseId": "UCRr1xG_2WIDs18a6cIiCxeA",
                                        "browseEndpointContextSupportedConfigs": {
                                          "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_ARTIST" }
                                        }
                                      }
                                    },
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://lh3.googleusercontent.com/artist60.jpg", "width": 60, "height": 60 },
                                            { "url": "https://lh3.googleusercontent.com/artist120.jpg", "width": 120, "height": 120 }
                                          ]
                                        },
                                        "thumbnailCrop": "MUSIC_THUMBNAIL_CROP_CIRCLE",
                                        "thumbnailScale": "MUSIC_THUMBNAIL_SCALE_ASPECT_FILL"
                                      }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Daft Punk" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Artist" }, { "text": " · " }, { "text": "236M monthly audience" } ] }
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
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://i.ytimg.com/vi/abc123xyz_/hqdefault.jpg?sqp=cropped", "width": 400, "height": 225 }
                                          ]
                                        },
                                        "thumbnailCrop": "MUSIC_THUMBNAIL_CROP_UNSPECIFIED"
                                      }
                                    },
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
                                              { "text": "Video" },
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
                          },
                          {
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://yt3.googleusercontent.com/album60.jpg", "width": 60, "height": 60 },
                                            { "url": "https://yt3.googleusercontent.com/album544.jpg", "width": 544, "height": 544 }
                                          ]
                                        }
                                      }
                                    },
                                    "overlay": {
                                      "musicItemThumbnailOverlayRenderer": {
                                        "content": {
                                          "musicPlayButtonRenderer": {
                                            "playNavigationEndpoint": {
                                              "watchPlaylistEndpoint": { "playlistId": "OLAK5uy_testAlbumId" }
                                            }
                                          }
                                        }
                                      }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Random Access Memories" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": {
                                            "runs": [
                                              { "text": "Album" },
                                              { "text": " · " },
                                              {
                                                "text": "Daft Punk",
                                                "navigationEndpoint": {
                                                  "browseEndpoint": { "browseId": "UCRr1xG_2WIDs18a6cIiCxeA" }
                                                }
                                              },
                                              { "text": " · " },
                                              { "text": "2013" }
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
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://yt3.googleusercontent.com/playlist120.jpg", "width": 120, "height": 120 }
                                          ]
                                        }
                                      }
                                    },
                                    "overlay": {
                                      "musicItemThumbnailOverlayRenderer": {
                                        "content": {
                                          "musicPlayButtonRenderer": {
                                            "playNavigationEndpoint": {
                                              "watchPlaylistEndpoint": { "playlistId": "PLtestPlaylistId" }
                                            }
                                          }
                                        }
                                      }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Greatest Hits" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Playlist" }, { "text": " · " }, { "text": "Somebody" } ] }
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
                                          "text": { "runs": [ { "text": "Some Podcast" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Podcast" } ] }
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

    /**
     * A search whose thumbs carry the size tokens YouTube really serves — `=w60-h60-l90-rj`
     * on a cover, `=s120-c-k-c0x00ffffff-no-rj` on an avatar — alongside an album cover
     * that already asks for the target size and a row with no video id or type label (used
     * to prove nothing is downscaled and nothing crashes). The app is expected to re-ask
     * the crops at 544 square up front, so pages drawing the art large get real resolution.
     */
    val searchSizedThumbsResponse = """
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
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "dQw4w9WgXcQ" },
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://yt3.googleusercontent.com/GetLucky=w60-h60-l90-rj", "width": 60, "height": 60 },
                                            { "url": "https://yt3.googleusercontent.com/GetLucky=w120-h120-l90-rj", "width": 120, "height": 120 }
                                          ]
                                        }
                                      }
                                    },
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
                                              { "text": "Song" },
                                              { "text": " · " },
                                              { "text": "Daft Punk" }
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
                                    "navigationEndpoint": {
                                      "browseEndpoint": {
                                        "browseId": "UCRr1xG_2WIDs18a6cIiCxeA",
                                        "browseEndpointContextSupportedConfigs": {
                                          "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_ARTIST" }
                                        }
                                      }
                                    },
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://yt3.googleusercontent.com/DaftPunk=s120-c-k-c0x00ffffff-no-rj", "width": 120, "height": 120 }
                                          ]
                                        }
                                      }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Daft Punk" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Artist" }, { "text": " · " }, { "text": "236M monthly audience" } ] }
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
                                    "thumbnail": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://yt3.googleusercontent.com/RAM=w544-h544-l90-rj", "width": 544, "height": 544 }
                                          ]
                                        }
                                      }
                                    },
                                    "overlay": {
                                      "musicItemThumbnailOverlayRenderer": {
                                        "content": {
                                          "musicPlayButtonRenderer": {
                                            "playNavigationEndpoint": {
                                              "watchPlaylistEndpoint": { "playlistId": "OLAK5uy_testAlbumId" }
                                            }
                                          }
                                        }
                                      }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Random Access Memories" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Album" }, { "text": " · " }, { "text": "Daft Punk" } ] }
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

    /**
     * An album page's track shelf (what `browse` answers for an `OLAK5uy…` id): two tracks
     * with video ids and an ATV play button, each linking the album it sits on — the link
     * the player's album line is read from — and one row without a video id and no
     * `musicVideoType` to fall back on, so it drops.
     */
    val browsePlaylistResponse = """
        {
          "contents": {
            "twoColumnBrowseResultsRenderer": {
              "secondaryContents": {
                "sectionListRenderer": {
                  "contents": [
                    {
                      "musicPlaylistShelfRenderer": {
                        "contents": [
                          {
                            "musicResponsiveListItemRenderer": {
                              "playlistItemData": { "videoId": "zKSsP2084nU" },
                              "overlay": {
                                "musicItemThumbnailOverlayRenderer": {
                                  "content": {
                                    "musicPlayButtonRenderer": {
                                      "playNavigationEndpoint": {
                                        "watchEndpoint": {
                                          "videoId": "zKSsP2084nU",
                                          "watchEndpointMusicSupportedConfigs": {
                                            "watchEndpointMusicConfig": { "musicVideoType": "MUSIC_VIDEO_TYPE_ATV" }
                                          }
                                        }
                                      }
                                    }
                                  }
                                }
                              },
                              "flexColumns": [
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": { "runs": [ { "text": "Give Life Back to Music" } ] }
                                  }
                                },
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": {
                                      "runs": [
                                        {
                                          "text": "Daft Punk",
                                          "navigationEndpoint": { "browseEndpoint": { "browseId": "UCRr1xG_2WIDs18a6cIiCxeA" } }
                                        }
                                      ]
                                    }
                                  }
                                },
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": {
                                      "runs": [
                                        {
                                          "text": "Random Access Memories",
                                          "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_K8qWMWVqXGi" } }
                                        }
                                      ]
                                    }
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "musicResponsiveListItemRenderer": {
                              "playlistItemData": { "videoId": "iNjGNNoUjkk" },
                              "flexColumns": [
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": { "runs": [ { "text": "Instant Crush" } ] }
                                  }
                                },
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": {
                                      "runs": [
                                        {
                                          "text": "Daft Punk",
                                          "navigationEndpoint": { "browseEndpoint": { "browseId": "UCRr1xG_2WIDs18a6cIiCxeA" } }
                                        }
                                      ]
                                    }
                                  }
                                },
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": {
                                      "runs": [
                                        {
                                          "text": "Random Access Memories",
                                          "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_K8qWMWVqXGi" } }
                                        }
                                      ]
                                    }
                                  }
                                }
                              ]
                            }
                          },
                          {
                            "musicResponsiveListItemRenderer": {
                              "flexColumns": [
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": { "runs": [ { "text": "Unplayable Row" } ] }
                                  }
                                },
                                {
                                  "musicResponsiveListItemFlexColumnRenderer": {
                                    "text": {
                                      "runs": [
                                        {
                                          "text": "Somebody",
                                          "navigationEndpoint": { "browseEndpoint": { "browseId": "UCsomebody" } }
                                        }
                                      ]
                                    }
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
        }
    """.trimIndent()

    /**
     * An artist page's song shelf (what `browse` answers for a `UC…` id): the songs the
     * page leads with, in order, with no type label — only the play button's `ATV` to say
     * they are catalog audio rather than uploads. The first row carries the columns an
     * artist page puts behind the name (play count, then the album linked with `MPREb…`,
     * one further along than on an album page — which is why the parse searches for the
     * link); the second has no album column at all, for a track the page does not name one
     * for. The shelf's foot names its own "Show all" (`bottomText`/`bottomEndpoint`), which
     * is the door to the channel's full-song auto-playlist — the id the app offers as more.
     */
    val browseArtistResponse = """
        {
          "contents": {
            "singleColumnBrowseResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "contents": [
                          {
                            "musicShelfRenderer": {
                              "contents": [
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "J7p4bzqLvCw" },
                                    "overlay": {
                                      "musicItemThumbnailOverlayRenderer": {
                                        "content": {
                                          "musicPlayButtonRenderer": {
                                            "playNavigationEndpoint": {
                                              "watchEndpoint": {
                                                "videoId": "J7p4bzqLvCw",
                                                "watchEndpointMusicSupportedConfigs": {
                                                  "watchEndpointMusicConfig": { "musicVideoType": "MUSIC_VIDEO_TYPE_ATV" }
                                                }
                                              }
                                            }
                                          }
                                        }
                                      }
                                    },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Blinding Lights" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": {
                                            "runs": [
                                              {
                                                "text": "The Weeknd",
                                                "navigationEndpoint": { "browseEndpoint": { "browseId": "UCG6aD1Xj1h7R793sVbGPfMg" } }
                                              }
                                            ]
                                          }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "4.8B plays" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": {
                                            "runs": [
                                              {
                                                "text": "After Hours",
                                                "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_TH6Wut5eTMQ" } }
                                              }
                                            ]
                                          }
                                        }
                                      }
                                    ]
                                  }
                                },
                                {
                                  "musicResponsiveListItemRenderer": {
                                    "playlistItemData": { "videoId": "3_g2un5M350" },
                                    "flexColumns": [
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": { "runs": [ { "text": "Starboy (feat. Daft Punk)" } ] }
                                        }
                                      },
                                      {
                                        "musicResponsiveListItemFlexColumnRenderer": {
                                          "text": {
                                            "runs": [
                                              {
                                                "text": "The Weeknd",
                                                "navigationEndpoint": { "browseEndpoint": { "browseId": "UCG6aD1Xj1h7R793sVbGPfMg" } }
                                              }
                                            ]
                                          }
                                        }
                                      }
                                    ]
                                  }
                                }
                              ],
                              "bottomText": { "runs": [ { "text": "Show all" } ] },
                              "bottomEndpoint": {
                                "browseEndpoint": {
                                  "browseId": "VLOLAK5uy_testAllSongs",
                                  "browseEndpointContextSupportedConfigs": {
                                    "browseEndpointContextMusicConfig": { "pageType": "MUSIC_PAGE_TYPE_PLAYLIST" }
                                  }
                                }
                              }
                            }
                          },
                          {
                            "musicCarouselShelfRenderer": {
                                "header": {
                                  "musicCarouselShelfBasicHeaderRenderer": {
                                    "title": {
                                      "runs": [
                                        {
                                          "text": "Albums",
                                          "navigationEndpoint": {
                                            "browseEndpoint": {
                                              "browseId": "UCG6aD1Xj1h7R793sVbGPfMg",
                                              "params": "albumsParams"
                                            }
                                          }
                                        }
                                      ]
                                    }
                                  }
                                },
                                "contents": [
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": {
                                        "runs": [
                                          {
                                            "text": "After Hours",
                                            "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_TH6Wut5eTMQ" } }
                                          }
                                        ]
                                      },
                                      "subtitle": { "runs": [ { "text": "2020" } ] },
                                      "thumbnailRenderer": {
                                        "musicThumbnailRenderer": {
                                          "thumbnail": {
                                            "thumbnails": [
                                              { "url": "https://yt3.googleusercontent.com/AfterHours=w120-h120", "width": 120, "height": 120 }
                                            ]
                                          }
                                        }
                                      },
                                      "thumbnailOverlay": {
                                        "musicItemThumbnailOverlayRenderer": {
                                          "content": {
                                            "musicPlayButtonRenderer": {
                                              "playNavigationEndpoint": {
                                                "watchPlaylistEndpoint": { "playlistId": "OLAK5uy_afterHours" }
                                              }
                                            }
                                          }
                                        }
                                      }
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicCarouselShelfRenderer": {
                                "header": {
                                  "musicCarouselShelfBasicHeaderRenderer": {
                                    "title": {
                                      "runs": [
                                        {
                                          "text": "Singles & EPs",
                                          "navigationEndpoint": {
                                            "browseEndpoint": {
                                              "browseId": "UCG6aD1Xj1h7R793sVbGPfMg",
                                              "params": "singlesParams"
                                            }
                                          }
                                        }
                                      ]
                                    }
                                  }
                                },
                                "contents": [
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": {
                                        "runs": [
                                          {
                                            "text": "Blinding Lights",
                                            "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_blindingLights" } }
                                          }
                                        ]
                                      },
                                      "subtitle": { "runs": [ { "text": "2019" } ] },
                                      "thumbnailRenderer": {
                                        "musicThumbnailRenderer": {
                                          "thumbnail": {
                                            "thumbnails": [
                                              { "url": "https://yt3.googleusercontent.com/BlindingLights=w120-h120", "width": 120, "height": 120 }
                                            ]
                                          }
                                        }
                                      }
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicCarouselShelfRenderer": {
                                "header": {
                                  "musicCarouselShelfBasicHeaderRenderer": {
                                    "title": {
                                      "runs": [ { "text": "Videos" } ]
                                    }
                                  }
                                },
                                "contents": [
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": {
                                        "runs": [ { "text": "Blinding Lights (Official Video)" } ]
                                      },
                                      "subtitle": {
                                        "runs": [
                                          { "text": "The Weeknd" },
                                          { "text": " • 1.2B views" }
                                        ]
                                      },
                                      "navigationEndpoint": { "watchEndpoint": { "videoId": "4NRXx6U8ABQ" } },
                                      "thumbnailRenderer": {
                                        "musicThumbnailRenderer": {
                                          "thumbnail": {
                                            "thumbnails": [
                                              { "url": "https://i.ytimg.com/vi/4NRXx6U8ABQ/hqdefault.jpg", "width": 480, "height": 360 }
                                            ]
                                          }
                                        }
                                      }
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicCarouselShelfRenderer": {
                                "header": {
                                  "musicCarouselShelfBasicHeaderRenderer": {
                                    "title": {
                                      "runs": [ { "text": "Related" } ]
                                    }
                                  }
                                },
                                "contents": [
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": {
                                        "runs": [
                                          {
                                            "text": "Daft Punk",
                                            "navigationEndpoint": { "browseEndpoint": { "browseId": "UCRr1xG_2WIDs18a6cIiCxeA" } }
                                          }
                                        ]
                                      },
                                      "subtitle": { "runs": [ { "text": "8.3M subscribers" } ] },
                                      "thumbnailRenderer": {
                                        "musicThumbnailRenderer": {
                                          "thumbnail": {
                                            "thumbnails": [
                                              { "url": "https://yt3.googleusercontent.com/DaftPunk=s120", "width": 120, "height": 120 }
                                            ]
                                          }
                                        }
                                      }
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

    /** An artist shelf's "See all" list (what `browse` answers for a `UC…` id plus the shelf's
     *  params): a grid of the same two-row cards the shelf showed. The first card carries the
     *  play button's audio playlist; the second names none, so its collection falls back to the
     *  album page's own `MPREb…` id. */
    val artistAlbumsSectionResponse = """
        {
          "contents": {
            "singleColumnBrowseResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "contents": [
                          {
                            "gridRenderer": {
                              "items": [
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": {
                                      "runs": [
                                        {
                                          "text": "After Hours",
                                          "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_TH6Wut5eTMQ" } }
                                        }
                                      ]
                                    },
                                    "subtitle": { "runs": [ { "text": "2020" } ] },
                                    "thumbnailRenderer": {
                                      "musicThumbnailRenderer": {
                                        "thumbnail": {
                                          "thumbnails": [
                                            { "url": "https://yt3.googleusercontent.com/AfterHours=w120-h120", "width": 120, "height": 120 }
                                          ]
                                        }
                                      }
                                    },
                                    "thumbnailOverlay": {
                                      "musicItemThumbnailOverlayRenderer": {
                                        "content": {
                                          "musicPlayButtonRenderer": {
                                            "playNavigationEndpoint": {
                                              "watchPlaylistEndpoint": { "playlistId": "OLAK5uy_afterHours" }
                                            }
                                          }
                                        }
                                      }
                                    }
                                  }
                                },
                                {
                                  "musicTwoRowItemRenderer": {
                                    "title": {
                                      "runs": [
                                        {
                                          "text": "Starboy",
                                          "navigationEndpoint": { "browseEndpoint": { "browseId": "MPREb_starboy" } }
                                        }
                                      ]
                                    },
                                    "subtitle": { "runs": [ { "text": "2016" } ] }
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
            ],
            "formats": []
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

    /**
     * What the engine answers for either endpoint, overridable per test.
     *
     * On `music.youtube.com` the path picks the endpoint (search vs browse) and, for browse,
     * the `browseId` in the body picks the page shape: `UC…` is an artist, anything else a
     * collection — exactly the split `browse` itself makes. Stream URLs — any host that is
     * not one of the three endpoints — answer 206 to every probe by default, which is "this
     * URL works" and lets the repository tests pass through the player's reachability check
     * untouched. Tests about that check pass [reachable] to refuse some or all of them,
     * exactly as YouTube does to its adaptive URLs.
     */
    fun client(
        search: String = searchResponse,
        player: String = playerResponse,
        browse: String = browsePlaylistResponse,
        artistBrowse: String = browseArtistResponse,
        artistSection: String = artistAlbumsSectionResponse,
        reachable: (String) -> Boolean = { true },
    ): HttpClient {
        val engine = MockEngine { request ->
            when {
                request.url.host == "music.youtube.com" &&
                    request.url.encodedPath.contains("browse") -> {
                    val body = (request.body as? TextContent)?.text.orEmpty()
                    val response = when {
                        "\"params\":" in body -> artistSection
                        "\"browseId\":\"UC" in body -> artistBrowse
                        else -> browse
                    }
                    respond(response, HttpStatusCode.OK, jsonHeaders)
                }

                request.url.host == "music.youtube.com" ->
                    respond(search, HttpStatusCode.OK, jsonHeaders)

                request.url.host == "www.youtube.com" ->
                    respond(player, HttpStatusCode.OK, jsonHeaders)

                else ->
                    if (reachable(request.url.toString())) {
                        respond("", HttpStatusCode.PartialContent, jsonHeaders)
                    } else {
                        respond("", HttpStatusCode.Forbidden, jsonHeaders)
                    }
            }
        }
        return HttpClient(engine)
    }

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
}
