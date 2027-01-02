/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.dynamic

import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

class DynamicKeyboardStackTest :
    BehaviorSpec({
        Given("an empty stack") {
            When("a key is pressed") {
                val stack = DynamicKeyboardStack()
                stack.push("kana_a", caret = 0)

                Then("the pushed keyboard is shown") {
                    stack.displayIndexFor(0) shouldBe 0
                    stack.keyboardAt(1, "base") shouldBe "kana_a"
                }
            }
        }

        Given("a single confirmed key") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 1, caret = 1)

            Then("the slot maps back to its keyboard") {
                stack.displayIndexFor(0) shouldBe 0
                stack.displayIndexFor(1) shouldBe 1
                stack.keyboardAt(1, "base") shouldBe "kana_a"
            }
        }

        Given("a key that does not extend the raw input") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 0, caret = 0)

            Then("the provisional slot is kept") {
                stack.isEmpty shouldBe false
                stack.keyboardAt(1, "base") shouldBe "kana_a"
            }
        }

        Given("a rewritten pre-edit that keeps the same length") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 1, caret = 1)
            stack.push("kana_b", caret = 1)
            stack.sync(length = 2, caret = 2)
            // A schema may rewrite the pre-edit (e.g. tone collapse) without
            // changing the raw input, which used to remove the newest slot.
            stack.sync(length = 1, caret = 1)

            Then("no confirmed slot is removed") {
                stack.size shouldBe 2
                stack.keyboardAt(stack.displayIndexFor(2), "base") shouldBe "kana_b"
            }
        }

        Given("a three-step chain whose last key does not grow the raw input") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 1, caret = 1)
            stack.push("kana_b", caret = 1)
            stack.sync(length = 2, caret = 2)
            stack.push("base", caret = 2)
            stack.sync(length = 2, caret = 2)

            Then("each step is still reachable") {
                stack.keyboardAt(stack.displayIndexFor(1), "base") shouldBe "kana_a"
                stack.keyboardAt(stack.displayIndexFor(2), "base") shouldBe "kana_b"
                stack.size shouldBe 3
            }
        }

        Given("two confirmed keys") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 1, caret = 1)
            stack.push("kana_b", caret = 1)
            stack.sync(length = 2, caret = 2)

            Then("the caret selects the matching keyboard") {
                stack.keyboardAt(stack.displayIndexFor(0), "base") shouldBe "base"
                stack.keyboardAt(stack.displayIndexFor(1), "base") shouldBe "kana_a"
                stack.keyboardAt(stack.displayIndexFor(2), "base") shouldBe "kana_b"
            }
        }

        Given("a key that produces multiple characters") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_long", caret = 0)
            stack.sync(length = 3, caret = 3)

            Then("the slot covers the whole run") {
                stack.size shouldBe 1
                stack.displayIndexFor(1) shouldBe 1
                stack.displayIndexFor(3) shouldBe 1
            }

            When("one character is deleted") {
                stack.sync(length = 2, caret = 2, isDelete = true)

                Then("the slot is kept") {
                    stack.size shouldBe 1
                    stack.displayIndexFor(2) shouldBe 1
                }
            }
        }

        Given("a composition that is fully deleted") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 1, caret = 1)
            stack.push("kana_b", caret = 1)
            stack.sync(length = 2, caret = 2)
            stack.sync(length = 0, caret = 0, isDelete = true)

            Then("the stack is empty") {
                stack.isEmpty shouldBe true
            }
        }

        Given("a key inserted in the middle of a composition") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 3, caret = 3)

            When("another key is pressed after the first character") {
                stack.push("kana_b", caret = 1)
                stack.sync(length = 4, caret = 2)

                Then("each caret position selects the right keyboard") {
                    stack.keyboardAt(stack.displayIndexFor(1), "base") shouldBe "kana_a"
                    stack.keyboardAt(stack.displayIndexFor(2), "base") shouldBe "kana_b"
                    stack.keyboardAt(stack.displayIndexFor(4), "base") shouldBe "kana_a"
                }
            }
        }

        Given("a middle deletion across slots") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 1, caret = 1)
            stack.push("kana_b", caret = 1)
            stack.sync(length = 2, caret = 2)
            stack.sync(length = 1, caret = 1, isDelete = true)

            Then("only the matching slot is removed") {
                stack.size shouldBe 1
                stack.keyboardAt(stack.displayIndexFor(0), "base") shouldBe "base"
                stack.keyboardAt(stack.displayIndexFor(1), "base") shouldBe "kana_a"
            }
        }

        Given("a chain that ends on the original keyboard") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 1, caret = 1)
            stack.push("kana_b", caret = 1)
            stack.sync(length = 2, caret = 2)
            stack.push("base", caret = 2)
            stack.sync(length = 3, caret = 3)

            Then("the original keyboard is shown at the end of the chain") {
                stack.keyboardAt(stack.displayIndexFor(3), "base") shouldBe "base"
            }

            When("one character is deleted at a time") {
                stack.sync(length = 2, caret = 2, isDelete = true)
                val afterFirst = stack.keyboardAt(stack.displayIndexFor(2), "base")
                stack.sync(length = 1, caret = 1, isDelete = true)
                val afterSecond = stack.keyboardAt(stack.displayIndexFor(1), "base")
                stack.sync(length = 0, caret = 0, isDelete = true)

                Then("the keyboard walks back through the whole chain") {
                    afterFirst shouldBe "kana_b"
                    afterSecond shouldBe "kana_a"
                    stack.isEmpty shouldBe true
                }
            }
        }

        Given("a reset") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 1, caret = 1)
            stack.clear()

            Then("the stack forgets everything") {
                stack.isEmpty shouldBe true
                stack.displayIndexFor(0) shouldBe 0
            }
        }
    })
