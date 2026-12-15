package app.halia.domain.session

import app.halia.domain.session.SessionRules.ExpiryCheck
import app.halia.domain.session.SessionRules.Return
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRulesTest {

    private val now = 1_765_000_000_000L

    @Test
    fun `a timed session ends after the chosen minutes`() {
        assertEquals(now + 5 * 60_000L, SessionRules.timedExpiry(now, 5))
        assertEquals(now + 15 * 60_000L, SessionRules.timedExpiry(now, 15))
        assertEquals(now, SessionRules.timedExpiry(now, 0))
    }

    @Test
    fun `an open session technically lasts 12 hours`() {
        assertEquals(now + 12 * 3600_000L, SessionRules.openExpiry(now))
    }

    @Test
    fun `a session is active strictly before its expiry`() {
        val expiry = now + 1
        assertTrue(SessionRules.isActive(expiry, now))
        assertFalse(SessionRules.isActive(expiry, expiry))
        assertFalse(SessionRules.isActive(expiry, expiry + 1))
        assertFalse("no session stored", SessionRules.isActive(0L, now))
    }

    @Test
    fun `an open session counts as open only while active`() {
        val expiry = SessionRules.openExpiry(now)
        assertTrue(SessionRules.isOpen(openFlag = true, expiryMs = expiry, nowMs = now))
        assertFalse(SessionRules.isOpen(openFlag = false, expiryMs = expiry, nowMs = now))
        assertFalse(SessionRules.isOpen(openFlag = true, expiryMs = expiry, nowMs = expiry))
    }

    @Test
    fun `leaving is recorded only while a session is active`() {
        assertTrue(SessionRules.recordsLeave(now + 1, now))
        assertFalse(SessionRules.recordsLeave(now, now))
        assertFalse(SessionRules.recordsLeave(0L, now))
    }

    @Test
    fun `remaining seconds round up`() {
        assertEquals(1L, SessionRules.remainingSeconds(now + 1, now))
        assertEquals(1L, SessionRules.remainingSeconds(now + 1000, now))
        assertEquals(2L, SessionRules.remainingSeconds(now + 1001, now))
        assertEquals(300L, SessionRules.remainingSeconds(now + 300_000, now))
    }

    @Test
    fun `remaining seconds are 0 once expired or without a session`() {
        assertEquals(0L, SessionRules.remainingSeconds(now, now))
        assertEquals(0L, SessionRules.remainingSeconds(now - 5_000, now))
        assertEquals(0L, SessionRules.remainingSeconds(0L, now))
    }

    @Test
    fun `progress goes from 0 to 1 over the session`() {
        val start = now
        val expiry = SessionRules.timedExpiry(start, 10)
        assertEquals(0f, SessionRules.progress(start, expiry, start), 0f)
        assertEquals(0.5f, SessionRules.progress(start, expiry, start + 5 * 60_000L), 1e-6f)
        assertEquals(1f, SessionRules.progress(start, expiry, expiry), 0f)
    }

    @Test
    fun `progress is clamped outside the session`() {
        val expiry = SessionRules.timedExpiry(now, 10)
        assertEquals(0f, SessionRules.progress(now, expiry, now - 60_000L), 0f)
        assertEquals(1f, SessionRules.progress(now, expiry, expiry + 60_000L), 0f)
    }

    @Test
    fun `progress is 0 without a valid session`() {
        assertEquals(0f, SessionRules.progress(0L, 0L, now), 0f)
        assertEquals(0f, SessionRules.progress(now, now, now), 0f)
        assertEquals(0f, SessionRules.progress(now, now - 1, now), 0f)
    }

    @Test
    fun `coming back without a recorded leave changes nothing`() {
        assertEquals(Return.NOT_AWAY, SessionRules.onReturn(0L, now))
        assertEquals(Return.NOT_AWAY, SessionRules.onReturn(-1L, now))
    }

    @Test
    fun `coming back within the grace period resumes the session`() {
        assertEquals(Return.RESUME, SessionRules.onReturn(now, now))
        assertEquals(Return.RESUME, SessionRules.onReturn(now - 59_999L, now))
    }

    @Test
    fun `being away for the grace period or longer ends the session`() {
        assertEquals(Return.EXPIRE, SessionRules.onReturn(now - 60_000L, now))
        assertEquals(Return.EXPIRE, SessionRules.onReturn(now - 3600_000L, now))
    }

    @Test
    fun `a leave recorded in the future (clock moved back) resumes`() {
        assertEquals(Return.RESUME, SessionRules.onReturn(now + 3600_000L, now))
    }

    @Test
    fun `the grace period can be overridden`() {
        assertEquals(Return.RESUME, SessionRules.onReturn(now - 9_999L, now, graceMs = 10_000L))
        assertEquals(Return.EXPIRE, SessionRules.onReturn(now - 10_000L, now, graceMs = 10_000L))
    }

    @Test
    fun `an open session needs no expiry check`() {
        assertEquals(ExpiryCheck.None, SessionRules.expiryCheck(true, now + 1_000L, now))
    }

    @Test
    fun `an expired session is due now`() {
        assertEquals(ExpiryCheck.DueNow, SessionRules.expiryCheck(false, now, now))
        assertEquals(ExpiryCheck.DueNow, SessionRules.expiryCheck(false, now - 1, now))
        assertEquals(ExpiryCheck.DueNow, SessionRules.expiryCheck(false, 0L, now))
    }

    @Test
    fun `an expired open session is due now too (v1 quirk)`() {
        // isOpen is false once the 12 hours are over, so the time-up pause shows even though
        // the user chose a session without timer.
        val expiry = SessionRules.openExpiry(now)
        val later = expiry + 1
        val open = SessionRules.isOpen(openFlag = true, expiryMs = expiry, nowMs = later)
        assertEquals(ExpiryCheck.DueNow, SessionRules.expiryCheck(open, expiry, later))
    }

    @Test
    fun `a running session is checked 250 ms after it ends`() {
        assertEquals(ExpiryCheck.After(1_250L), SessionRules.expiryCheck(false, now + 1_000L, now))
        assertEquals(ExpiryCheck.After(251L), SessionRules.expiryCheck(false, now + 1L, now))
    }
}
