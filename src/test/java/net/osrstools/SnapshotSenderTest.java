package net.osrstools;

import java.util.concurrent.atomic.AtomicBoolean;
import okhttp3.OkHttpClient;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SnapshotSenderTest
{
	@Test
	public void parseCodeAcceptsShortAlphanumeric()
	{
		assertEquals("Ab12", SnapshotSender.parseCode("{\"code\":\"Ab12\"}"));
		assertEquals("QUESTCODE1", SnapshotSender.parseCode("{\"code\":\"QUESTCODE1\",\"ok\":true}"));
		assertNull(SnapshotSender.parseCode("{\"code\":\"../evil\"}"));
		assertNull(SnapshotSender.parseCode("{\"code\":\"https://evil.example\"}"));
		assertNull(SnapshotSender.parseCode("{\"url\":\"https://osrstools.net\"}"));
		assertNull(SnapshotSender.parseCode("{}"));
		assertTrue(SnapshotSender.isValidCode("abc123"));
		assertFalse(SnapshotSender.isValidCode("a"));
	}

	@Test
	public void sendPathDoesNotStartWhenDisabled()
	{
		AtomicBoolean enabled = new AtomicBoolean(false);
		SnapshotSender sender = new SnapshotSender(new OkHttpClient(), enabled::get);

		assertNotNull(sender.blockReason(true));
		assertTrue(sender.blockReason(true).toLowerCase().contains("enable"));
		assertFalse(sender.tryBeginSend(true));
		assertFalse(sender.isInFlight());
	}

	@Test
	public void sendPathBlocksWhenNotLoggedInEvenIfEnabled()
	{
		SnapshotSender sender = new SnapshotSender(new OkHttpClient(), () -> true);
		assertNotNull(sender.blockReason(false));
		assertFalse(sender.tryBeginSend(false));
	}
}
