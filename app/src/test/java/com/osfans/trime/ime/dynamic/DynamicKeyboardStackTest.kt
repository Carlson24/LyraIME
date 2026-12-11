// SPDX-FileCopyrightText: 2015 - 2026 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

package com.osfans.trime.ime.dynamic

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

        Given("a key that produces no pre-edit text") {
            val stack = DynamicKeyboardStack()
            stack.push("kana_a", caret = 0)
            stack.sync(length = 0, caret = 0)

            Then("the provisional slot is dropped") {
                stack.isEmpty shouldBe true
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
                stack.sync(length = 2, caret = 2)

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
            stack.sync(length = 0, caret = 0)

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
            stack.sync(length = 1, caret = 1)

            Then("only the matching slot is removed") {
                stack.size shouldBe 1
                stack.keyboardAt(stack.displayIndexFor(0), "base") shouldBe "base"
                stack.keyboardAt(stack.displayIndexFor(1), "base") shouldBe "kana_a"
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
