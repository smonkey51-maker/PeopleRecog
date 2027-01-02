package it.nforcolin.peoplerecog.update

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "it")
class AvvisoVersioneTest {
    private val ctx: Application = RuntimeEnvironment.getApplication()
    private val n = ctx.getSystemService(NotificationManager::class.java)
    private fun titoli() = shadowOf(n).allNotifications.map { it.extras.getString(Notification.EXTRA_TITLE).orEmpty() }

    @Before fun permesso() = shadowOf(ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @Test fun avvisaUnaVoltaPerVersione() {
        AvvisoVersione.pronta(ctx, 8)
        assertTrue(titoli().single().endsWith("aggiornamento pronto"))
        n.cancelAll()
        AvvisoVersione.pronta(ctx, 8)
        assertEquals(0, titoli().size)
        AvvisoVersione.pronta(ctx, 9)
        assertEquals(1, titoli().size)
    }

    @Test fun senzaPermessoRiprovaDopo() {
        shadowOf(ctx).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        AvvisoVersione.pronta(ctx, 8)
        assertEquals(0, titoli().size)
        permesso()
        AvvisoVersione.pronta(ctx, 8)
        assertEquals(1, titoli().size)
    }

    @Test fun installataAManoTaceDaSolaLoDice() {
        AvvisoVersione.pronta(ctx, 8)
        AvvisoVersione.aggiornata(ctx, 8)
        assertEquals(0, titoli().size)
        AvvisoVersione.consegnata(ctx, 9)
        AvvisoVersione.aggiornata(ctx, 9)
        assertTrue(titoli().single().endsWith("aggiornata"))
    }
}
