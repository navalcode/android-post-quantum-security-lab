package dev.navalcode.pqlab.core

import javax.crypto.AEADBadTagException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeTest {
    @Test
    fun confirmationIsAuthenticatedAndOfferCanBeConsumedOnce() {
        ExchangeSession().use { origin ->
            ExchangeSession().use { peer ->
                val offer = origin.createOffer()
                val proof = peer.encapsulate(offer)
                val tampered =
                    proof.replacingPayload(
                        checkNotNull(proof.payload).copyOf().apply {
                            this[0] = (this[0].toInt() xor 1).toByte()
                        },
                    )
                assertThrows(AEADBadTagException::class.java) { origin.confirm(tampered) }
                origin.confirm(proof)
                assertThrows(IllegalStateException::class.java) { origin.confirm(proof) }
            }
        }
    }

    @Test
    fun aConfirmationForAnotherPublicKeyIsRejected() {
        ExchangeSession().use { origin ->
            ExchangeSession().use { peer ->
                origin.createOffer()
                assertThrows(IllegalArgumentException::class.java) {
                    origin.confirm(origin.encapsulate(peer.createOffer()))
                }
            }
        }
    }

    @Test
    fun signingVerifiesTheExactMessage() {
        ExchangeSession().use { session ->
            val signed = session.sign()
            assertTrue(session.verify(signed))
            assertFalse(session.verify(signed.replacingPayload("altered".encodeToByteArray())))
        }
    }
}
