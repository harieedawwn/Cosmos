package tech.idct.clipra.core.testing

import org.junit.rules.ExternalResource

/** A rule that runs [action] before the ones inside it, as before an activity starts. */
fun before(action: () -> Unit) = object : ExternalResource() {
    override fun before() = action()
}
