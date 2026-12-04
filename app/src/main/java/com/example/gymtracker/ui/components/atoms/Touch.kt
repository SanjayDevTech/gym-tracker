package com.example.gymtracker.ui.components.atoms

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Swallows every touch landing on this element, so nothing behind it reacts.
 *
 * A bar drawn over scrolling content only *looks* solid. `background()` paints pixels; it does
 * not claim touches. Compose hit-tests the topmost sibling first, but a subtree with no
 * pointer-input node is not a hit at all, so the tap falls through to the card scrolled
 * underneath.
 *
 * Material3's app bars used to supply this for free, being built on `Surface`, which carries an
 * empty `pointerInput` for exactly this purpose. From 1.5.0-alpha28 they are a plain `Box`, whose
 * only pointer handler is drag-to-collapse, present only with a `scrollBehavior`. This app is on
 * an earlier alpha today; the modifier keeps the bars solid across that BOM update.
 *
 * Nothing is consumed. Being hit is enough to keep the siblings below out of the hit path, and
 * consuming would break the bar's own buttons, which are children of the node this sits on.
 * The same fix as Foodprint's (3b63c7e).
 */
fun Modifier.swallowTouches(): Modifier =
    pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
