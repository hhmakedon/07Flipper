package com.flipper07.jobs;

import com.flipper07.controller.FlippingPlugin;
import com.flipper07.utilities.WikiDataSource;
import com.flipper07.utilities.WikiRequest;
import com.flipper07.utilities.WikiRequestWrapper;
import com.google.gson.JsonSyntaxException;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.GameState;
import net.runelite.api.WorldType;
import okhttp3.*;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

/**
 * Responsible for handling all of the requests for wiki realtime data and ensuring too many requests aren't being made.
 */
@Slf4j
public class WikiDataFetcherJob {
    /**
     * The OSRS Wiki asks API users to send a descriptive User-Agent. It must not contain personal details.
     */
    public static final String USER_AGENT = "07Flipper RuneLite plugin";
    /** The fastest refresh allowed; the wiki's latest prices only change about once a minute. */
    public static final int MIN_REQUEST_INTERVAL = 60; //seconds
    public static volatile int requestInterval = MIN_REQUEST_INTERVAL; //seconds, set from the config
    FlippingPlugin plugin;
    ScheduledExecutorService executor;
    OkHttpClient httpClient;
    List<BiConsumer<WikiRequestWrapper, Instant>> subscribers = new ArrayList<>();
    Future wikiDataFetchTask;
    Instant timeOfLastRequestCompletion;
    boolean inFlightRequest = false;
    WikiDataSource source = WikiDataSource.REGULAR;
    private long requestGeneration;


    public WikiDataFetcherJob(FlippingPlugin plugin, OkHttpClient httpClient) {
        this.plugin = plugin;
        this.httpClient = httpClient;
        this.executor = Executors.newSingleThreadScheduledExecutor();
    }

    public synchronized void subscribe(BiConsumer<WikiRequestWrapper, Instant> subscriber) {
        subscribers.add(subscriber);
    }

    public void start() {
        wikiDataFetchTask = executor.scheduleAtFixedRate(() -> this.attemptToFetchWikiData(false), 5,1, TimeUnit.SECONDS);
        log.debug("started wiki fetching job");
    }

    public void stop() {
        if (wikiDataFetchTask != null && !wikiDataFetchTask.isCancelled()) {
            wikiDataFetchTask.cancel(true);
        }
        //this job owns its executor (a new instance is created on every plugin start up), so
        //shut the executor down to release its thread; otherwise every disable/enable cycle
        //of the plugin leaks a thread
        executor.shutdownNow();
        log.debug("shut down wiki fetching job");
    }

    public synchronized void onWorldSwitch(EnumSet<WorldType> worldType) {
        source = WikiDataSource.fromWorldType(worldType);
        log.debug("Requesting wiki prices from the {} market", source);
        attemptToFetchWikiData(true);
    }

    /** The market prices are currently requested for. */
    public synchronized WikiDataSource getSource() {
        return source;
    }


    /** Sets how often prices are fetched, never faster than once a minute. */
    public static void setRequestInterval(int seconds) {
        requestInterval = Math.max(MIN_REQUEST_INTERVAL, seconds);
    }

    //only problem with this is that then master panel will be visible even if they have opened and then closed the panel
    //as long as they haven't opened another plugin. But if they have another plugin open or they haven't opened the panel
    //then masterpanel.isVisible() will correctly return false.
    private boolean shouldFetch() {
        boolean lastRequestOldEnough = timeOfLastRequestCompletion == null || Instant.now().minus(requestInterval, ChronoUnit.SECONDS).isAfter(timeOfLastRequestCompletion);
        //for the purpose of SlotStateDrawer, we need wiki data even if the master panel is not visible, but only
        //if the user has slot enhancement enabled. With "Keep prices live" on (the default), prices stay fresh
        //every minute while the player is logged in, whether or not the panel is open.
        boolean keepLive = plugin.getConfig().alwaysRefreshPrices() && plugin.getClient().getGameState() == GameState.LOGGED_IN;
        return (keepLive || plugin.getMasterPanel().isVisible() || plugin.shouldEnhanceSlots()) && !inFlightRequest && lastRequestOldEnough;
    }

    public synchronized void attemptToFetchWikiData(boolean force) {
        if (!force && !shouldFetch()) {
            return;
        }
        inFlightRequest = true;
        long generation = ++requestGeneration;
        WikiDataSource source = this.source;
        Request request = new Request.Builder().header("User-Agent", USER_AGENT).url(source.getLatestUrl()).build();
        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                completeRequest(generation, source, null);
            }

            @Override
            public void onResponse(Call call, Response response) {
                WikiRequest result = null;
                try (response) {
                    if (response.isSuccessful() && response.body() != null) {
                        result = plugin.gson.fromJson(response.body().string(), WikiRequest.class);
                    }
                } catch (IOException | JsonSyntaxException e) {
                    log.debug("Could not read wiki prices", e);
                } finally {
                    completeRequest(generation, source, result);
                }
            }
        });
    }

    private void completeRequest(long generation, WikiDataSource source, WikiRequest result) {
        // Notify subscribers OUTSIDE the job monitor: subscribers (e.g. the plugin's
        // onWikiFetch) run arbitrary work on this OkHttp callback thread, and holding the
        // monitor meanwhile blocks the scheduler thread and world-switch fetch attempts
        // that also need it (up to deadlock if a subscriber takes a lock held while
        // attempting a fetch).
        List<BiConsumer<WikiRequestWrapper, Instant>> toNotify;
        Instant completedAt;
        synchronized (this) {
            // A world switch or forced refresh may have started a newer request.
            if (generation != requestGeneration) {
                return;
            }
            completedAt = Instant.now();
            timeOfLastRequestCompletion = completedAt;
            inFlightRequest = false;
            if (result == null) {
                return;
            }
            toNotify = new ArrayList<>(subscribers);
        }
        WikiRequestWrapper wrapper = new WikiRequestWrapper(result, source);
        toNotify.forEach(subscriber -> subscriber.accept(wrapper, completedAt));
    }
}
