package android.net

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Regression tests for the platform traffic parsers.
 *
 * Windows `netstat -e` used to be matched by the localized word "Bytes"/"Байт",
 * but the child process writes in the OEM code page (cp866 on Russian Windows),
 * so the match failed and the UI always showed "counters unavailable".
 */
class TrafficStatsTest {

    @Test
    fun windowsEnglishOutputUsesFirstNumericRow() {
        val output = """
            Interface Statistics

                                       Received            Sent

            Bytes                     99621125       184641838
            Unicast packets             477583          517697
            Non-unicast packets           1235          367447
            Discards                         0               0
            Errors                           0               1
            Unknown protocols                0
        """.trimIndent()

        val values = TrafficStats.parseWindowsNetstat(output)
        assertEquals(99621125L, values?.get(0))
        assertEquals(184641838L, values?.get(1))
    }

    @Test
    fun windowsLocalizedOutputIsParsedWithoutReadingTheWords() {
        // Any decoding is fine because only the digits are read.
        val output = "Интерфейсная статистика\n\n" +
            "                           Принято            Отправлено\n\n" +
            "Байт                       123456789       987654321\n" +
            "Пакетов принято            477583          517697\n"

        val values = TrafficStats.parseWindowsNetstat(output)
        assertEquals(123456789L, values?.get(0))
        assertEquals(987654321L, values?.get(1))
    }

    @Test
    fun windowsOutputWithoutCountersReturnsNull() {
        assertNull(TrafficStats.parseWindowsNetstat("Interface Statistics\n\nReceived Sent\n"))
    }

    @Test
    fun linuxSkipsLoopbackAndContainerInterfaces() {
        val output = """
            Inter-|   Receive                                                |  Transmit
             face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
                lo:    1000      10    0    0    0     0          0         0     2000      20    0    0    0     0       0          0
              eth0:    5000      50    0    0    0     0          0         0     6000      60    0    0    0     0       0          0
             wlan0:    7000      70    0    0    0     0          0         0     8000      80    0    0    0     0       0          0
           docker0:    9000      90    0    0    0     0          0         0    10000     100    0    0    0     0       0          0
        """.trimIndent()

        val values = TrafficStats.parseProcNetDev(output)
        assertEquals(12000L, values?.get(0))
        assertEquals(14000L, values?.get(1))
    }

    @Test
    fun linuxOnlyLoopbackReturnsNull() {
        val output = """
            Inter-|   Receive                                                |  Transmit
             face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
                lo:    1000      10    0    0    0     0          0         0     2000      20    0    0    0     0       0          0
        """.trimIndent()

        assertNull(TrafficStats.parseProcNetDev(output))
    }
}
