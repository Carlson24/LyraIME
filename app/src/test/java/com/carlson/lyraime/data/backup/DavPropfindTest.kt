/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.backup

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import okhttp3.HttpUrl.Companion.toHttpUrl

class DavPropfindTest :
    BehaviorSpec({
        Given("a Nextcloud style PROPFIND response") {
            val parent = "https://cloud.example.com/remote.php/dav/files/user/Rime/".toHttpUrl()
            val xml =
                """
                <?xml version="1.0"?>
                <d:multistatus xmlns:d="DAV:">
                  <d:response>
                    <d:href>/remote.php/dav/files/user/Rime/</d:href>
                    <d:propstat>
                      <d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
                      <d:status>HTTP/1.1 200 OK</d:status>
                    </d:propstat>
                  </d:response>
                  <d:response>
                    <d:href>/remote.php/dav/files/user/Rime/a1b2c3d4/</d:href>
                    <d:propstat>
                      <d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
                      <d:status>HTTP/1.1 200 OK</d:status>
                    </d:propstat>
                  </d:response>
                  <d:response>
                    <d:href>/remote.php/dav/files/user/Rime/%E6%88%91%E7%9A%84%E8%AE%BE%E5%A4%87/</d:href>
                    <d:propstat>
                      <d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
                      <d:status>HTTP/1.1 200 OK</d:status>
                    </d:propstat>
                  </d:response>
                  <d:response>
                    <d:href>/remote.php/dav/files/user/Rime/notes.userdb.txt</d:href>
                    <d:propstat>
                      <d:prop><d:resourcetype/></d:prop>
                      <d:status>HTTP/1.1 200 OK</d:status>
                    </d:propstat>
                  </d:response>
                  <d:response>
                    <d:href>/remote.php/dav/files/user/Rime/a1b2c3d4/ignored/</d:href>
                    <d:propstat>
                      <d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
                      <d:status>HTTP/1.1 200 OK</d:status>
                    </d:propstat>
                  </d:response>
                  <d:response>
                    <d:href>/remote.php/dav/files/user/Other/</d:href>
                    <d:propstat>
                      <d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
                      <d:status>HTTP/1.1 200 OK</d:status>
                    </d:propstat>
                  </d:response>
                </d:multistatus>
                """.trimIndent()

            When("parsed") {
                val items = parsePropfind(xml, parent)

                Then("it lists direct children with decoded names") {
                    items shouldBe listOf(
                        DavItem("a1b2c3d4", isCollection = true),
                        DavItem("我的设备", isCollection = true),
                        DavItem("notes.userdb.txt", isCollection = false),
                    )
                }
            }
        }

        Given("a response without namespace prefixes") {
            val parent = "https://cloud.example.com/dav/Rime/".toHttpUrl()
            val xml =
                """
                <multistatus xmlns="DAV:">
                  <response>
                    <href>https://cloud.example.com/dav/Rime/device-b/</href>
                    <propstat>
                      <prop><resourcetype><collection/></resourcetype></prop>
                      <status>HTTP/1.1 200 OK</status>
                    </propstat>
                  </response>
                  <response>
                    <href>/dav/Rime/file.txt</href>
                    <propstat>
                      <prop><resourcetype/></prop>
                      <status>HTTP/1.1 200 OK</status>
                    </propstat>
                  </response>
                </multistatus>
                """.trimIndent()

            When("parsed") {
                val items = parsePropfind(xml, parent)

                Then("absolute URLs and absolute paths are both resolved") {
                    items shouldBe listOf(
                        DavItem("device-b", isCollection = true),
                        DavItem("file.txt", isCollection = false),
                    )
                }
            }
        }

        Given("a response containing unsafe entries") {
            val parent = "https://cloud.example.com/dav/Rime/".toHttpUrl()
            val xml =
                """
                <multistatus xmlns="DAV:">
                  <response>
                    <href>/dav/Rime/../secret/</href>
                    <propstat><prop><resourcetype><collection/></resourcetype></prop></propstat>
                  </response>
                  <response>
                    <href>/dav/Rime/a%2Fb/</href>
                    <propstat><prop><resourcetype><collection/></resourcetype></prop></propstat>
                  </response>
                  <response>
                    <href>/dav/Rime/</href>
                    <propstat><prop><resourcetype><collection/></resourcetype></prop></propstat>
                  </response>
                  <response>
                    <href>/dav/Rime/pc/</href>
                    <propstat><prop><resourcetype><collection/></resourcetype></prop></propstat>
                  </response>
                </multistatus>
                """.trimIndent()

            When("parsed") {
                val items = parsePropfind(xml, parent)

                Then("only the safe direct child is returned") {
                    items shouldBe listOf(DavItem("pc", isCollection = true))
                }
            }
        }
    })
