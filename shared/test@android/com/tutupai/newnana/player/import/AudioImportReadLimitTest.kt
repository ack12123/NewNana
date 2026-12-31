package com.tutupai.newnana.player.import

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AudioImportReadLimitTest {
    @Test
    fun exactLimitIsAccepted() =
        runBlocking {
            val expected = byteArrayOf(1, 2, 3, 4)
            assertContentEquals(expected, readAudioBytesBounded(ByteArrayInputStream(expected), maxBytes = 4))
        }

    @Test
    fun oversizedUnknownStreamIsRejectedBeforeAllocatingItsFullContent() =
        runBlocking {
            var delivered = 0
            val input =
                object : InputStream() {
                    override fun read(): Int {
                        delivered++
                        return 1
                    }

                    override fun read(
                        buffer: ByteArray,
                        offset: Int,
                        length: Int,
                    ): Int {
                        repeat(length) { buffer[offset + it] = 1 }
                        delivered += length
                        return length
                    }
                }
            assertFailsWith<AudioReadLimitException> { readAudioBytesBounded(input, maxBytes = 8) }
            assertEquals(9, delivered)
        }

    @Test
    fun emptyStreamStaysEmptyForTheExistingValidatorToReject() =
        runBlocking {
            assertTrue(readAudioBytesBounded(ByteArrayInputStream(byteArrayOf()), maxBytes = 8).isEmpty())
        }

    @Test
    fun cancellationIsCheckedBetweenProviderReads() =
        runBlocking {
            val job = Job()
            var reads = 0
            val input =
                object : InputStream() {
                    override fun read(): Int = 1

                    override fun read(
                        buffer: ByteArray,
                        offset: Int,
                        length: Int,
                    ): Int {
                        reads++
                        buffer[offset] = 1
                        job.cancel()
                        return 1
                    }
                }
            assertFailsWith<CancellationException> { withContext(job) { readAudioBytesBounded(input, maxBytes = 8) } }
            assertEquals(1, reads)
        }
}
