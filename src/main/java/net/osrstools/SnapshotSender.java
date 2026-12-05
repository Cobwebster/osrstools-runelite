package net.osrstools;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

@Slf4j
public class SnapshotSender
{
	/**
	 * Must match the site origin the browser opens (www). Apex {@code osrstools.net}
	 * 307s to www and OkHttp will not reliably replay POSTs across that redirect.
	 */
	public static final String SNAPSHOT_URL = OsrsToolsPlugin.API_ORIGIN + "/api/runelite/snapshot";
	public static final String USER_AGENT = "OSRSTools-RuneLite/" + OsrsToolsPlugin.PLUGIN_VERSION;
	public static final long COOLDOWN_MS = TimeUnit.SECONDS.toMillis(5);

	private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
	private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9]{4,32}$");

	private final OkHttpClient httpClient;
	private final BooleanSupplier sendEnabled;

	private volatile long lastSendAttemptMs;
	private volatile boolean inFlight;

	public SnapshotSender(OkHttpClient okHttpClient, BooleanSupplier sendEnabled)
	{
		this.httpClient = okHttpClient.newBuilder()
			.connectTimeout(10, TimeUnit.SECONDS)
			.readTimeout(20, TimeUnit.SECONDS)
			.writeTimeout(20, TimeUnit.SECONDS)
			.callTimeout(30, TimeUnit.SECONDS)
			.build();
		this.sendEnabled = sendEnabled;
	}

	public boolean isInFlight()
	{
		return inFlight;
	}

	public String blockReason(boolean loggedIn)
	{
		if (!sendEnabled.getAsBoolean())
		{
			return "Enable “Send snapshots to osrstools.net” in the plugin settings first.";
		}
		if (!loggedIn)
		{
			return "Log in first.";
		}
		if (inFlight)
		{
			return "Send already in progress.";
		}
		long wait = COOLDOWN_MS - (System.currentTimeMillis() - lastSendAttemptMs);
		if (lastSendAttemptMs > 0 && wait > 0)
		{
			return "Wait a few seconds before sending again.";
		}
		return null;
	}

	public boolean tryBeginSend(boolean loggedIn)
	{
		if (blockReason(loggedIn) != null)
		{
			return false;
		}
		inFlight = true;
		lastSendAttemptMs = System.currentTimeMillis();
		return true;
	}

	public void post(String jsonBody, ResultHandler handler)
	{
		if (!sendEnabled.getAsBoolean())
		{
			inFlight = false;
			handler.onFailure("Sending is disabled in the plugin settings.");
			return;
		}

		Request request = new Request.Builder()
			.url(SNAPSHOT_URL)
			.header("User-Agent", USER_AGENT)
			.post(RequestBody.create(JSON, jsonBody))
			.build();

		httpClient.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				inFlight = false;
				log.debug("OSRSTools snapshot POST failed", e);
				handler.onFailure("Could not reach osrstools.net.");
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (Response res = response)
				{
					ResponseBody body = res.body();
					String text = body != null ? body.string() : "";
					if (!res.isSuccessful())
					{
						inFlight = false;
						handler.onFailure("Server error HTTP " + res.code() + ".");
						return;
					}

					String code = parseCode(text);
					inFlight = false;
					if (code == null)
					{
						handler.onFailure("Server response was missing a valid code.");
						return;
					}
					handler.onSuccess(code);
				}
				catch (Exception ex)
				{
					inFlight = false;
					log.debug("OSRSTools snapshot response parse failed", ex);
					handler.onFailure("Could not read the server response.");
				}
			}
		});
	}

	public void cancelInFlightFlag()
	{
		inFlight = false;
	}

	static String parseCode(String responseBody)
	{
		if (responseBody == null || responseBody.isEmpty())
		{
			return null;
		}

		try
		{
			JsonObject json = new JsonParser().parse(responseBody).getAsJsonObject();
			if (!json.has("code") || json.get("code").isJsonNull())
			{
				return null;
			}
			String code = json.get("code").getAsString();
			return isValidCode(code) ? code : null;
		}
		catch (Exception ex)
		{
			return null;
		}
	}

	static boolean isValidCode(String code)
	{
		return code != null && CODE_PATTERN.matcher(code).matches();
	}

	public interface ResultHandler
	{
		void onSuccess(String code);

		void onFailure(String message);
	}
}
