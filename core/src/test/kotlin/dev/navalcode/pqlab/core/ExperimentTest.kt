package dev.navalcode.pqlab.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class ExperimentTest(private val algorithm: Algorithm) {
    @Test
    fun performsRealOperationsAndExpectedChecks() {
        val registry = createRegistry()
        val report = ExperimentRunner(registry).run(algorithm, Policy.ANY_EXPLICIT_ALGORITHM, 2, 1)
        assertTrue(report.timings.isNotEmpty())
        assertTrue(
            report.timings.all {
                it.minNs <= it.medianNs && it.medianNs <= it.p95Ns && it.p95Ns <= it.maxNs
            },
        )
        assertEquals(2, report.samples)
        assertEquals(1, report.warmups)
        val expected =
            when (algorithm) {
                Algorithm.MLKEM512,
                Algorithm.MLKEM768,
                Algorithm.MLKEM1024 -> setOf(Check.SECRETS_MATCH, Check.IMPLICIT_REJECTION)
                Algorithm.ECDH,
                Algorithm.X25519 -> setOf(Check.SECRETS_MATCH)
                Algorithm.AES128,
                Algorithm.AES256 -> setOf(Check.PLAINTEXT_MATCH, Check.ALTERED_CIPHERTEXT_REJECTED)
                Algorithm.SHA256,
                Algorithm.SHA512 -> setOf(Check.DIGEST_CHANGES)
                else -> setOf(Check.AUTHENTIC_MESSAGE, Check.ALTERED_MESSAGE_REJECTED)
            }
        assertEquals(expected, report.outcome.checks)
        val size = report.outcome.sizes.associate { it.item to it.count }
        when (algorithm) {
            Algorithm.MLKEM512 -> assertEquals(listOf(800, 1632, 768, 32), kemSizes(size))
            Algorithm.MLKEM768 -> assertEquals(listOf(1184, 2400, 1088, 32), kemSizes(size))
            Algorithm.MLKEM1024 -> assertEquals(listOf(1568, 3168, 1568, 32), kemSizes(size))
            Algorithm.MLDSA44 -> assertEquals(listOf(1312, 2560, 2420), signatureSizes(size))
            Algorithm.MLDSA65 -> assertEquals(listOf(1952, 4032, 3309), signatureSizes(size))
            Algorithm.MLDSA87 -> assertEquals(listOf(2592, 4896, 4627), signatureSizes(size))
            Algorithm.SLHDSA -> assertEquals(listOf(32, 64, 17088), signatureSizes(size))
            Algorithm.AES128 -> assertEquals(16, size[Item.SECRET_KEY])
            Algorithm.AES256,
            Algorithm.HMAC -> assertEquals(32, size[Item.SECRET_KEY])
            Algorithm.SHA256 -> assertEquals(32, size[Item.DIGEST])
            Algorithm.SHA512 -> assertEquals(64, size[Item.DIGEST])
            Algorithm.RSA -> assertEquals(256, size[Item.SIGNATURE])
            Algorithm.X25519,
            Algorithm.ECDH -> assertEquals(32, size[Item.SHARED_SECRET])
            Algorithm.ECDSA -> assertTrue(size.getValue(Item.SIGNATURE) > 0)
        }
    }

    private fun kemSizes(sizes: Map<Item, Int>) =
        listOf(Item.PUBLIC_KEY, Item.PRIVATE_KEY, Item.CIPHERTEXT, Item.SHARED_SECRET)
            .map(sizes::getValue)

    private fun signatureSizes(sizes: Map<Item, Int>) =
        listOf(Item.PUBLIC_KEY, Item.PRIVATE_KEY, Item.SIGNATURE).map(sizes::getValue)

    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0}") fun algorithms() = Algorithm.entries
    }
}

class RegistryTest {
    @Test
    fun policyRejectsClassicalSelectionWithoutFallback() {
        assertThrows(IllegalArgumentException::class.java) {
            createRegistry().select(Algorithm.RSA, Policy.POST_QUANTUM_ONLY)
        }
    }

    @Test
    fun missingRegistrationCannotSelectAnotherAlgorithm() {
        val registry = CryptoRegistry(emptyMap())
        assertEquals(false, registry.capability(Algorithm.MLKEM768).available)
        assertThrows(IllegalArgumentException::class.java) {
            registry.select(Algorithm.MLKEM768, Policy.POST_QUANTUM_ONLY)
        }
    }

    @Test
    fun checkpointCancelsBeforeNextSample() {
        var calls = 0
        assertThrows(InterruptedException::class.java) {
            ExperimentRunner(createRegistry()).run(
                Algorithm.SHA256,
                Policy.ANY_EXPLICIT_ALGORITHM,
                3,
                0,
            ) {
                if (++calls == 2) throw InterruptedException()
            }
        }
        assertEquals(2, calls)
    }
}
