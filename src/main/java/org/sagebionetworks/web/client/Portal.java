package org.sagebionetworks.web.client;

import static com.google.common.util.concurrent.Futures.getDone;
import static com.google.common.util.concurrent.Futures.whenAllComplete;
import static com.google.common.util.concurrent.MoreExecutors.directExecutor;

import com.google.common.util.concurrent.FluentFuture;
import com.google.gwt.activity.shared.ActivityManager;
import com.google.gwt.core.client.EntryPoint;
import com.google.gwt.core.client.GWT;
import com.google.gwt.core.client.RunAsyncCallback;
import com.google.gwt.dom.client.Document;
import com.google.gwt.dom.client.Element;
import com.google.gwt.event.shared.EventBus;
import com.google.gwt.place.shared.Place;
import com.google.gwt.place.shared.PlaceController;
import com.google.gwt.place.shared.PlaceHistoryHandler;
import com.google.gwt.user.client.History;
import com.google.gwt.user.client.Timer;
import com.google.gwt.user.client.Window;
import com.google.gwt.user.client.ui.RootPanel;
import com.google.gwt.user.client.ui.SimplePanel;
import java.util.HashMap;
import org.sagebionetworks.schema.adapter.JSONObjectAdapter;
import org.sagebionetworks.web.client.jsinterop.IsEditingStore;
import org.sagebionetworks.web.client.jsinterop.SynapseSessionManagerJs;
import org.sagebionetworks.web.client.jsinterop.swcapp.SWCApp;
import org.sagebionetworks.web.client.jsinterop.swcapp.SWCAppOptions;
import org.sagebionetworks.web.client.mvp.AppActivityMapper;
import org.sagebionetworks.web.client.mvp.AppPlaceHistoryMapper;
import org.sagebionetworks.web.client.utils.Callback;
import org.sagebionetworks.web.client.widget.footer.Footer;
import org.sagebionetworks.web.client.widget.header.Header;

/**
 * Entry point classes define <code>onModuleLoad()</code>.
 */
public class Portal implements EntryPoint {

  // If there's a failure to load the code from the server, how long (in ms) should we wait before
  // trying again...
  public static final int CODE_LOAD_DELAY = 5000;

  // We use Dagger to create all of our objects
  private static final PortalGinInjector ginjector =
    DaggerPortalGinInjector.create();
  private SimplePanel appWidget = new SimplePanel();

  public static final native void _consoleError(String message) /*-{
		console.error(message);
	}-*/;

  public static PortalGinInjector getInjector() {
    return ginjector;
  }

  /**
   * This is the entry point method.
   */
  public void onModuleLoad() {
    zeroOpacity(RootPanel.get("headerPanel"), RootPanel.get("rootPanel"));
    detectProxiedWebsiteAttack();
    // Test to see if client is instructed to load via "#!" fragment.
    // If detected, reload using a new path-based token scheme (required for SEO).
    // The GWT History class assumes tokens begin with '#', and we used to include the '!' as the prefix for all GWT Places.
    String initToken = History.getToken();
    if (initToken.length() > 0 && initToken.startsWith("!")) {
      String fullUrl = Window.Location.getHref();
      fullUrl = fullUrl.replace("#!", "");
      // SWC-6854: Also detect a tables query in the hash fragment.  If exist, move just the query to the hash fragment
      if (
        initToken.startsWith("!Synapse") && initToken.contains("/tables/query/")
      ) {
        fullUrl = fullUrl.replace("/tables/query/", "/tables/#query/");
      }
      Window.Location.assign(fullUrl);
    } else {
      // This is a split point where the browser can download the first large code file.
      GWT.runAsync(
        new RunAsyncCallback() {
          @Override
          public void onFailure(Throwable reason) {
            // SWC-2444: if there is a problem getting the code, try to reload the app after some time
            _consoleError(reason.getMessage());
            reloadApp(CODE_LOAD_DELAY);
          }

          @Override
          public void onSuccess() {
            try {
              // make sure jsni utils code is available to the client
              ginjector.getSynapseJSNIUtils();
              //SWC-7032: In parallel, execute RPCs for the feature flags, synapse properties, and access token to check for a user change
              FluentFuture<JSONObjectAdapter> featureFlagConfigFuture =
                ginjector.getSynapseJavascriptClient().getFeatureFlagConfig();
              FluentFuture<HashMap<String, String>> synapsePropertiesFuture =
                ginjector
                  .getSynapseProperties()
                  .getInitSynapsePropertiesFuture();

              FluentFuture
                .from(
                  whenAllComplete(
                    featureFlagConfigFuture,
                    synapsePropertiesFuture
                  )
                    .call(
                      () -> {
                        try {
                          JSONObjectAdapter featureFlagConfig = getDone(
                            featureFlagConfigFuture
                          );
                          ginjector
                            .getFeatureFlagConfig()
                            .setJson(featureFlagConfig.toString());
                        } catch (Exception e1) {
                          // Error in feature flag initialization
                          e1.printStackTrace();
                        }
                        EventBus eventBus = ginjector.getEventBus();
                        AppPlaceHistoryMapper historyMapper = GWT.create(
                          AppPlaceHistoryMapper.class
                        );
                        Element appRootContainer = Document
                          .get()
                          .createDivElement();
                        Document.get().getBody().appendChild(appRootContainer);
                        GlobalApplicationState appState =
                          ginjector.getGlobalApplicationState();
                        Html5Historian.setHistory(
                          SWCApp.startSWCApp(
                            appRootContainer,
                            SWCAppOptions.create(
                              IsEditingStore.of(appState),
                              () ->
                                Window.confirm(
                                  DisplayConstants.NAVIGATE_AWAY_CONFIRMATION_MESSAGE
                                )
                            )
                          )
                        );
                        Html5Historian historian = new Html5Historian();
                        SynapsePlaceController placeController =
                          new SynapsePlaceController(
                            eventBus,
                            GWT.create(PlaceController.DefaultDelegate.class)
                          );

                        // Start ActivityManager for the main widget with our ActivityMapper
                        AppActivityMapper activityMapper =
                          new AppActivityMapper(
                            ginjector,
                            new SynapseJSNIUtilsImpl(),
                            null
                          );
                        ActivityManager activityManager = new ActivityManager(
                          activityMapper,
                          eventBus
                        );
                        activityManager.setDisplay(appWidget);

                        // All pages get added to the root panel
                        appWidget.addStyleName("rootPanel");

                        // Start PlaceHistoryHandler with our PlaceHistoryMapper
                        historian.listen(token -> {
                          Place place = historyMapper.getPlace(token);
                          if (place != null) {
                            placeController.setWhere(place);
                          }
                        });
                        final PlaceHistoryHandler historyHandler =
                          new PlaceHistoryHandler(historyMapper, historian);
                        historyHandler.register(
                          placeController,
                          eventBus,
                          AppActivityMapper.getDefaultPlace()
                        );
                        Header header = ginjector.getHeader();
                        RootPanel.get("headerPanel").add(header);
                        Footer footer = ginjector.getFooter();
                        RootPanel.get("footerPanel").add(footer);

                        RootPanel.get("rootPanel").add(appWidget);
                        RootPanel.get("initialLoadingUI").setVisible(false);
                        fullOpacity(
                          RootPanel.get("headerPanel"),
                          RootPanel.get("rootPanel")
                        );
                        final GlobalApplicationState globalApplicationState =
                          ginjector.getGlobalApplicationState();
                        globalApplicationState.setPlaceController(
                          placeController
                        );
                        globalApplicationState.setAppPlaceHistoryMapper(
                          historyMapper
                        );

                        // Init SRC endpoints (needs synapseProperties to be loaded)
                        globalApplicationState.initSRCEndpoints();
                        // start timer to check for Synapse outage or scheduled maintenance
                        ginjector.getSynapseStatusDetector().start();
                        // Bind + start the session manager
                        ginjector
                          .getAuthenticationController()
                          .bindToSessionManager(getSynapseSessionManager());
                        getSynapseSessionManager().start();

                        FluentFuture
                          .from(
                            whenAllComplete(
                              // Checking the session may result in a redirect, so this must be invoked after `setPlaceController`
                              ginjector
                                .getAuthenticationController()
                                .getCheckForUserChangeFuture()
                            )
                              .call(
                                () -> {
                                  globalApplicationState.init(
                                    new Callback() {
                                      @Override
                                      public void invoke() {
                                        // listen for window close (or navigating away)
                                        registerWindowClosingHandler(
                                          globalApplicationState
                                        );
                                        globalApplicationState.initHashChangeHandler();

                                        // start version timer
                                        ginjector.getVersionTimer().start();
                                        // Goes to place represented on URL or default place
                                        historyHandler.handleCurrentHistory();
                                        globalApplicationState.initializeDropZone();
                                        globalApplicationState.initializeToastContainer();
                                        // initialize the view default columns so that they're ready when we need them (do this by constructing that singleton object)
                                        ginjector.getViewDefaultColumns();

                                        // start a timer to check to see if we're approaching the max allowable space in the web storage.
                                        // clears out the web storage (cache) if this is the case.
                                        ginjector
                                          .getWebStorageMaxSizeDetector()
                                          .start();

                                        // SWC-7004: Update global store with current React context
                                        globalApplicationState.synchronizeReactContextWithGlobalStore();
                                      }
                                    }
                                  );
                                  return null;
                                },
                                directExecutor()
                              )
                          )
                          .catching(
                            Throwable.class,
                            e -> {
                              onFailure(e);
                              return null;
                            },
                            directExecutor()
                          );
                        return null;
                      },
                      directExecutor()
                    )
                )
                .catching(
                  Throwable.class,
                  e -> {
                    onFailure(e);
                    return null;
                  },
                  directExecutor()
                );
            } catch (Throwable e) {
              onFailure(e);
            }
          }
        }
      );
    }
  }

  public static void zeroOpacity(RootPanel... panels) {
    for (RootPanel panel : panels) {
      panel.removeStyleName("fullOpacity");
      panel.addStyleName("zeroOpacity");
    }
  }

  public static void fullOpacity(RootPanel... panels) {
    for (RootPanel panel : panels) {
      panel.removeStyleName("zeroOpacity");
      panel.addStyleName("fullOpacity");
    }
  }

  public void reloadApp(int delay) {
    Timer timer = new Timer() {
      public void run() {
        Window.Location.reload();
      }
    };
    timer.schedule(delay);
  }

  /**
   * SWC-6294: Block ability to proxy the website for click-jacking
   */
  public void detectProxiedWebsiteAttack() {
    String hostName = Window.Location.getHostName().toLowerCase();
    if (
      !hostName.endsWith(".synapse.org") &&
      !hostName.equals("127.0.0.1") &&
      !hostName.equals("localhost") &&
      !hostName.endsWith(".sagebase.org")
    ) {
      Window.Location.assign("https://www.synapse.org");
    }
  }

  private void registerWindowClosingHandler(
    final GlobalApplicationState globalApplicationState
  ) {
    Window.addWindowClosingHandler(
      new Window.ClosingHandler() {
        public void onWindowClosing(Window.ClosingEvent closingEvent) {
          if (globalApplicationState.isEditing()) closingEvent.setMessage(
            DisplayConstants.CLOSE_PORTAL_CONFIRMATION_MESSAGE
          );
        }
      }
    );
  }

  /**
   * Access the SynapseSessionManager singleton that was created in globalContext.js
   * and assigned to window.SynapseSessionManager.
   */
  private static native SynapseSessionManagerJs getSynapseSessionManager() /*-{
    return $wnd.SynapseSessionManager;
  }-*/;
}
