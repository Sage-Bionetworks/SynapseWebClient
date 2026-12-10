package org.sagebionetworks.web.client;

import static org.sagebionetworks.web.client.ServiceEntryPointUtils.fixServiceEntryPoint;
import static org.sagebionetworks.web.client.cookie.CookieKeys.ONESAGE_REDIRECT_COOKIE_KEY;
import static org.sagebionetworks.web.client.cookie.CookieKeys.SHOW_DATETIME_IN_UTC;
import static org.sagebionetworks.web.shared.WebConstants.REPO_SERVICE_URL_KEY;

import com.google.gwt.core.client.GWT;
import com.google.gwt.dom.client.Element;
import com.google.gwt.event.shared.EventBus;
import com.google.gwt.event.shared.UmbrellaException;
import com.google.gwt.place.shared.Place;
import com.google.gwt.user.client.Event;
import com.google.gwt.user.client.Event.NativePreviewEvent;
import com.google.gwt.user.client.rpc.AsyncCallback;
import com.google.gwt.user.client.ui.RootPanel;
import com.google.gwt.user.datepicker.client.CalendarUtil;
import elemental2.dom.DataTransferItem;
import elemental2.dom.DataTransferItemList;
import elemental2.dom.DomGlobal;
import elemental2.dom.DragEvent;
import elemental2.dom.EventListener;
import elemental2.dom.FileList;
import elemental2.dom.HTMLDivElement;
import elemental2.dom.HashChangeEvent;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.inject.Inject;
import jsinterop.base.Js;
import org.sagebionetworks.repo.model.EntityHeader;
import org.sagebionetworks.web.client.cache.ClientCache;
import org.sagebionetworks.web.client.cache.SessionStorage;
import org.sagebionetworks.web.client.cookie.CookieProvider;
import org.sagebionetworks.web.client.jsinterop.React;
import org.sagebionetworks.web.client.jsinterop.ReactDOMClient;
import org.sagebionetworks.web.client.jsinterop.ReactElement;
import org.sagebionetworks.web.client.jsinterop.SRC;
import org.sagebionetworks.web.client.jsinterop.context.ContextUtils;
import org.sagebionetworks.web.client.mvp.AppActivityMapper;
import org.sagebionetworks.web.client.mvp.AppPlaceHistoryMapper;
import org.sagebionetworks.web.client.place.LoginPlace;
import org.sagebionetworks.web.client.utils.Callback;
import org.sagebionetworks.web.client.utils.CallbackP;
import org.sagebionetworks.web.client.widget.entity.tabs.AbstractTablesTab;
import org.sagebionetworks.web.client.widget.footer.VersionState;

public class GlobalApplicationStateImpl implements GlobalApplicationState {

  public static final String RECENTLY_CHECKED_SYNAPSE_VERSION =
    "org.sagebionetworks.web.client.recently-checked-synapse-version";
  public static final String DEFAULT_REFRESH_PLACE = "Home:0";
  private SynapsePlaceController placeController;
  // eventName sent to /Portal/log for uncaught errors
  public static final String UNCAUGHT_ERROR_EVENT = "swc.uncaught_error";
  private CookieProvider cookieProvider;
  private AppPlaceHistoryMapper appPlaceHistoryMapper;
  private StackConfigServiceAsync stackConfigService;
  private PlaceChanger placeChanger;

  private EventBus eventBus;
  private List<EntityHeader> favorites;
  private boolean isEditing;
  private SynapseJSNIUtils synapseJSNIUtils;
  private GlobalApplicationStateView view;
  private String synapseVersion;
  private ClientCache localStorage;
  private GWTWrapper gwt;
  private boolean isShowingVersionAlert;
  private DateTimeUtils dateTimeUtils;
  private SynapseJavascriptClient jsClient;
  private SessionStorage sessionStorage;
  private CallbackP<FileList> fileListCallback;
  private SynapseProperties synapseProperties;
  private PortalGinInjector ginInjector;
  private final OneSageUtils oneSageUtils;

  private final List<Runnable> isEditingSubscriptions = new ArrayList<>();

  boolean isDragDropInitialized = false;
  boolean isToastContainerInitialized = false;
  /**
   * Last Place in the app
   */
  public static String LAST_PLACE =
    "org.sagebionetworks.synapse.place.last.place";
  public static final ArrayList<String> SAFE_TO_IGNORE_ERRORS = new ArrayList<
    String
  >();

  static {
    // Benign error thrown by VideoWidget (<video>). ResizeObserver was not able to deliver all
    // observations within a single animation frame.
    SAFE_TO_IGNORE_ERRORS.add("resizeobserver loop limit exceeded");
    // Server response was not json (html-based error page from the web server)
    SAFE_TO_IGNORE_ERRORS.add("error parsing json");
    // not actionable script errors
    SAFE_TO_IGNORE_ERRORS.add("script error. (:0)");
    SAFE_TO_IGNORE_ERRORS.add("unspecified error");
    SAFE_TO_IGNORE_ERRORS.add("unbekannter fehler");
    // DOM has changed such that insert of widget fails.  IconTextMixin.render() defers init, but the element is gone by the time it is called.
    SAFE_TO_IGNORE_ERRORS.add(
      "the node before which the new node is to be inserted is not a child of this node."
    );
    SAFE_TO_IGNORE_ERRORS.add(
      "die eigenschaft \"removechild\" eines undefinierten oder nullverweises kann nicht abgerufen werden."
    );
  }

  @Inject
  public GlobalApplicationStateImpl(
    GlobalApplicationStateView view,
    CookieProvider cookieProvider,
    EventBus eventBus,
    StackConfigServiceAsync stackConfigService,
    SynapseJSNIUtils synapseJSNIUtils,
    ClientCache localStorage,
    GWTWrapper gwt,
    DateTimeUtils dateTimeUtils,
    SynapseJavascriptClient jsClient,
    SynapseProperties synapseProperties,
    SessionStorage sessionStorage,
    PortalGinInjector ginInjector,
    OneSageUtils oneSageUtils
  ) {
    this.cookieProvider = cookieProvider;
    this.eventBus = eventBus;
    this.stackConfigService = stackConfigService;
    fixServiceEntryPoint(stackConfigService);
    this.synapseJSNIUtils = synapseJSNIUtils;
    this.localStorage = localStorage;
    this.dateTimeUtils = dateTimeUtils;
    this.gwt = gwt;
    this.view = view;
    this.jsClient = jsClient;
    isEditing = false;
    isShowingVersionAlert = false;
    this.synapseProperties = synapseProperties;
    this.sessionStorage = sessionStorage;
    this.ginInjector = ginInjector;
    this.oneSageUtils = oneSageUtils;
    initUncaughtExceptionHandler();
  }

  public void initUncaughtExceptionHandler() {
    GWT.setUncaughtExceptionHandler(
      new GWT.UncaughtExceptionHandler() {
        public void onUncaughtException(Throwable e) {
          handleUncaughtException(e);
        }
      }
    );
  }

  public static boolean isIgnoredErrorMessage(String error) {
    if (error == null || error.trim().isEmpty()) {
      return false;
    }
    String lowercaseError = error.toLowerCase();
    for (String ignoredError : SAFE_TO_IGNORE_ERRORS) {
      if (lowercaseError.contains(ignoredError)) {
        return true;
      }
    }
    return false;
  }

  public void handleUncaughtException(Throwable e) {
    try {
      if (!isIgnoredErrorMessage(e.getMessage())) {
        GWT.debugger();
        synapseJSNIUtils.consoleError(e);
        synapseJSNIUtils.logClientError(UNCAUGHT_ERROR_EVENT, unwrap(e));
      } else {
        synapseJSNIUtils.consoleLog("Ignoring error: " + e.getMessage());
      }
    } catch (Throwable t) {
      synapseJSNIUtils.consoleError(
        "Unable to log uncaught exception to server: " + t.getMessage()
      );
    }
  }

  public static Throwable unwrap(Throwable e) {
    if (e instanceof UmbrellaException) {
      UmbrellaException ue = (UmbrellaException) e;
      if (ue.getCauses().size() > 0) {
        return unwrap(ue.getCauses().iterator().next());
      }
    } else if (
      e instanceof com.google.web.bindery.event.shared.UmbrellaException
    ) {
      com.google.web.bindery.event.shared.UmbrellaException ue =
        (com.google.web.bindery.event.shared.UmbrellaException) e;
      if (ue.getCauses().size() > 0) {
        return unwrap(ue.getCauses().iterator().next());
      }
    }
    return e;
  }

  @Override
  public PlaceChanger getPlaceChanger() {
    if (placeChanger == null) {
      placeChanger =
        new PlaceChanger() {
          @Override
          public void goTo(Place place) {
            if (place != null) {
              // If we are not already on this page, go there.
              if (!placeController.getWhere().equals(place)) {
                try {
                  placeController.goTo(place);
                } catch (Exception e) {
                  synapseJSNIUtils.consoleError(e.getMessage());
                }
              } else {
                // We are already on this page but we want to force it to reload.
                placeController.showAgain(place);
              }
            }
          }
        };
    }
    return placeChanger;
  }

  @Override
  public void setPlaceController(SynapsePlaceController placeController) {
    this.placeController = placeController;
  }

  @Override
  public Place getLastPlace() {
    return getLastPlace(null);
  }

  @Override
  public Place getLastPlace(Place defaultPlace) {
    String historyValue = sessionStorage.getItem(
      GlobalApplicationStateImpl.LAST_PLACE
    );
    return getPlaceFromHistoryValue(historyValue, fixIfNull(defaultPlace));
  }

  @Override
  public void clearLastPlace() {
    sessionStorage.removeItem(GlobalApplicationStateImpl.LAST_PLACE);
  }

  @Override
  public void gotoLastPlace() {
    gotoLastPlace(null);
  }

  @Override
  public void gotoLastPlace(Place defaultPlace) {
    getPlaceChanger().goTo(getLastPlace(defaultPlace));
  }

  private Place fixIfNull(Place defaultPlace) {
    if (
      defaultPlace == null
    ) return AppActivityMapper.getDefaultPlace(); else return defaultPlace;
  }

  @Override
  public void setLastPlace(Place lastPlace) {
    if (appPlaceHistoryMapper != null) {
      sessionStorage.setItem(
        GlobalApplicationStateImpl.LAST_PLACE,
        appPlaceHistoryMapper.getToken(lastPlace)
      );
    }
  }

  @Override
  public Place getCurrentPlace() {
    // get the current place based on the current browser window history token
    String token = gwt.getCurrentHistoryToken();
    if (appPlaceHistoryMapper != null) {
      return appPlaceHistoryMapper.getPlace(token);
    }
    return null;
  }

  @Override
  public void setAppPlaceHistoryMapper(
    AppPlaceHistoryMapper appPlaceHistoryMapper
  ) {
    this.appPlaceHistoryMapper = appPlaceHistoryMapper;
  }

  @Override
  public AppPlaceHistoryMapper getAppPlaceHistoryMapper() {
    return appPlaceHistoryMapper;
  }

  /*
   * Private Methods
   */
  private Place getPlaceFromHistoryValue(
    String historyValue,
    Place defaultPlace
  ) {
    if (historyValue != null && appPlaceHistoryMapper != null) {
      Place place = appPlaceHistoryMapper.getPlace(historyValue);
      return place;
    } else return defaultPlace;
  }

  @Override
  public List<EntityHeader> getFavorites() {
    return favorites;
  }

  @Override
  public void setFavorites(List<EntityHeader> favorites) {
    this.favorites = favorites;
  }

  @Override
  public void checkVersionCompatibility(
    final AsyncCallback<VersionState> callback
  ) {
    // have we checked recently?
    String cachedVersion = localStorage.get(RECENTLY_CHECKED_SYNAPSE_VERSION);
    if (synapseVersion != null && cachedVersion != null) {
      if (callback != null) {
        callback.onSuccess(new VersionState(synapseVersion, false));
      }
      return;
    }
    // don't check for the next minute
    localStorage.put(
      RECENTLY_CHECKED_SYNAPSE_VERSION,
      Boolean.TRUE.toString(),
      new Date(System.currentTimeMillis() + 1000 * 60).getTime()
    );

    jsClient.getSynapseVersions(
      new AsyncCallback<String>() {
        @Override
        public void onSuccess(String versions) {
          if (synapseVersion == null) {
            synapseVersion = versions;
          }
          boolean isVersionChange = false;
          // synapse version is set on app load
          if (!synapseVersion.equals(versions)) {
            if (!isShowingVersionAlert) {
              view.showVersionOutOfDateGlobalMessage();
              isShowingVersionAlert = true;
              // update the synapse properties (including endpoints)
              init(null);
            }
            isVersionChange = true;
          }
          if (callback != null) {
            callback.onSuccess(
              new VersionState(synapseVersion, isVersionChange)
            );
          }
        }

        @Override
        public void onFailure(Throwable caught) {
          view.showGetVersionError(caught.getMessage());
          if (callback != null) {
            callback.onFailure(caught);
          }
        }
      }
    );
  }

  @Override
  public boolean isEditing() {
    return isEditing;
  }

  @Override
  public void setIsEditing(boolean isEditing) {
    boolean isChanged = this.isEditing != isEditing;
    this.isEditing = isEditing;
    ginInjector.getHeader().refresh();
    if (isChanged) {
      // notify subscribers of the change
      for (Runnable callback : isEditingSubscriptions) {
        callback.run();
      }
    }
  }

  @Override
  public Runnable subscribeToIsEditingChange(Runnable callback) {
    isEditingSubscriptions.add(callback);
    return () -> isEditingSubscriptions.remove(callback);
  }

  @Override
  public void pushCurrentPlace(Place targetPlace) {
    // only push this place into the history if it is a place change
    setCurrentPlaceInHistory(targetPlace, true);
  }

  @Override
  public void replaceCurrentPlace(Place targetPlace) {
    setCurrentPlaceInHistory(targetPlace, false);
  }

  private void setCurrentPlaceInHistory(Place targetPlace, boolean pushState) {
    // only push this place into the history if it is a place change
    try {
      if (targetPlace != null && !(targetPlace.equals(getCurrentPlace()))) {
        setLastPlace(getCurrentPlace());
        String token = appPlaceHistoryMapper.getToken(targetPlace);
        if (pushState) {
          gwt.newItem(token, false);
        } else {
          gwt.replaceItem(token, false);
        }
      }
      if (targetPlace != null) {
        // The page now shows this place, so Back/Forward to another of its URLs is a place change
        placeController.setWhere(targetPlace);
      }
    } catch (Throwable t) {
      synapseJSNIUtils.consoleError(t.getMessage());
    }
  }

  @Override
  public void initHashChangeHandler() {
    DomGlobal.window.addEventListener(
      "hashchange",
      event -> {
        HashChangeEvent hashChangeEvent = Js.uncheckedCast(event);
        onHashChange(hashChangeEvent.oldURL, hashChangeEvent.newURL);
      }
    );
  }

  /**
   * A table keeps its query in the URL fragment, and each new query pushes a history entry (see
   * {@link AbstractTablesTab#onQueryChange}). Back/Forward between two queries only changes the fragment, which is not a
   * place change, so this shows the page again to run the query in the URL.
   */
  public void onHashChange(String oldUrl, String newUrl) {
    if (
      !isEditing &&
      getUrlWithoutFragment(oldUrl).equals(getUrlWithoutFragment(newUrl)) &&
      (isTableQueryUrl(oldUrl) || isTableQueryUrl(newUrl))
    ) {
      getPlaceChanger().goTo(getCurrentPlace());
    }
  }

  private static String getUrlWithoutFragment(String url) {
    int fragmentIndex = url.indexOf('#');
    return fragmentIndex < 0 ? url : url.substring(0, fragmentIndex);
  }

  private static boolean isTableQueryUrl(String url) {
    int fragmentIndex = url.indexOf('#');
    return (
      fragmentIndex >= 0 &&
      url.startsWith(AbstractTablesTab.TABLE_QUERY_PREFIX, fragmentIndex)
    );
  }

  public String getSynapseVersion() {
    return synapseVersion;
  }

  @Override
  public void refreshPage() {
    // get the place associated to the current url
    AppPlaceHistoryMapper appPlaceHistoryMapper = getAppPlaceHistoryMapper();
    String url = synapseJSNIUtils.getCurrentURL();

    String placeToken = StringUtils.getGWTPlaceTokenFromURL(url);
    if (placeToken == null) {
      placeToken = DEFAULT_REFRESH_PLACE;
    }
    Place currentPlace = appPlaceHistoryMapper.getPlace(placeToken);
    // A reload: showAgain restarts the page even where a place change would keep it (a React feature's page).
    placeController.showAgain(currentPlace);
  }

  @Override
  public void setShowUTCTime(boolean showUTC) {
    Date yearFromNow = new Date();
    CalendarUtil.addMonthsToDate(yearFromNow, 12);
    cookieProvider.setCookie(
      SHOW_DATETIME_IN_UTC,
      Boolean.toString(showUTC),
      yearFromNow
    );
    dateTimeUtils.setShowUTCTime(showUTC);
  }

  @Override
  public boolean isShowingUTCTime() {
    return dateTimeUtils.isShowingUTCTime();
  }

  private static Integer timezoneOffsetMs = null;

  /**
   *
   * @return the time difference between UTC time and local time, in milliseconds
   */
  public static Integer getTimezoneOffsetMs() {
    if (timezoneOffsetMs == null) {
      timezoneOffsetMs = new Date().getTimezoneOffset() * 60 * 1000;
    }
    return timezoneOffsetMs;
  }

  public boolean isDragAndDropListenerSet() {
    return fileListCallback != null;
  }

  public void onDrop(FileList fileList) {
    if (isDragAndDropListenerSet()) {
      fileListCallback.invoke(fileList);
    }
  }

  @Override
  public void initializeToastContainer() {
    if (!isToastContainerInitialized) {
      isToastContainerInitialized = true;

      Element toastContainer = RootPanel.get("toastContainer").getElement();
      ReactElement component = React.createElementWithSynapseContext(
        SRC.SynapseComponents.SynapseToastContainer,
        null
      );
      ReactDOMClient.createRoot(toastContainer).render(component);
    }
  }

  @Override
  public void initializeDropZone() {
    if (!isDragDropInitialized) {
      isDragDropInitialized = true;
      HTMLDivElement dropZoneElement =
        (HTMLDivElement) DomGlobal.document.querySelector("[id=\"dropzone\"]");
      HTMLDivElement rootPanelElement =
        (HTMLDivElement) DomGlobal.document.querySelector("[id=\"rootPanel\"]");
      initializeDragDrop(this, dropZoneElement, rootPanelElement);
    }
  }

  private static boolean containsFile(DataTransferItemList items) {
    if (items == null || items.length == 0) return false;
    List<DataTransferItem> itemList = items.asList();
    for (int i = 0; i < itemList.size(); i++) {
      DataTransferItem item = itemList.get(i);
      if ("file".equals(item.kind)) {
        return true;
      }
    }
    return false;
  }

  private static void initializeDragDrop(
    GlobalApplicationStateImpl globalAppState,
    HTMLDivElement dropZone,
    HTMLDivElement rootPanel
  ) {
    try {
      Runnable showDropZone = () -> dropZone.style.set("display", "block");
      Runnable hideDropZone = () -> dropZone.style.set("display", "none");

      DomGlobal.window.addEventListener(
        "dragenter",
        e -> {
          if (globalAppState.isDragAndDropListenerSet()) {
            // Show the drop zone
            // SWC-7263: But only if there are files associated to the drag (not an anchor!)
            if (e instanceof DragEvent) {
              DragEvent dragEvent = (DragEvent) e;
              DataTransferItemList itemList = dragEvent.dataTransfer.items;
              boolean isDraggingFiles = containsFile(itemList);
              if (isDraggingFiles) {
                showDropZone.run();
              }
            }
          }
        }
      );

      EventListener allowDrag = e -> {
        // Allow drag if this is a drag event.

        if (e instanceof DragEvent) {
          DragEvent dragEvent = (DragEvent) e;
          dragEvent.dataTransfer.dropEffect = "copy";
          e.preventDefault();
        }
      };
      EventListener handleDrop = e -> {
        if (e instanceof DragEvent) {
          e.preventDefault();
          hideDropZone.run();
          globalAppState.onDrop(((DragEvent) e).dataTransfer.files);
        }
      };

      dropZone.addEventListener("dragenter", allowDrag);
      dropZone.addEventListener("dragover", allowDrag);

      dropZone.addEventListener("drop", handleDrop);
      dropZone.addEventListener("dragend", e -> hideDropZone.run());
      dropZone.addEventListener("dragleave", e -> hideDropZone.run());

      //if files are dropped into the root panel, then ignore the event (do not open file contents if user does not have the upload dialog open).
      rootPanel.addEventListener("drop", elemental2.dom.Event::preventDefault);
      rootPanel.addEventListener("dragenter", allowDrag);
      rootPanel.addEventListener("dragover", allowDrag);
    } catch (Exception e) {
      DomGlobal.console.error("Error on drag-and-drop initialization", e);
    }
  }

  @Override
  public void setDropZoneHandler(CallbackP<FileList> fileListCallback) {
    this.fileListCallback = fileListCallback;
  }

  @Override
  public void clearDropZoneHandler() {
    fileListCallback = null;
  }

  @Override
  public void initSRCEndpoints() {
    String repoServiceUrl = synapseProperties.getSynapseProperty(
      REPO_SERVICE_URL_KEY
    );
    // SRC's path constants already begin with a slash (e.g. "/repo/v1"), so the
    // endpoint must not end with one.
    String repoUrl = repoServiceUrl.substring(
      0,
      repoServiceUrl.indexOf("/repo/")
    );
    String portalUrl = gwt.getHostPrefix();
    if (!portalUrl.endsWith("/")) {
      portalUrl += "/";
    }
    view.initSRCEndpoints(repoUrl, portalUrl);
  }

  @Override
  public void init(final Callback finalCallback) {
    view.initGlobalViewProperties();
    view.exportReactNavigator(this);

    // SRC endpoints are already initialized by Portal.java before this is called.

    // Add a global click handler.
    view.addNativePreviewHandler(
      new Event.NativePreviewHandler() {
        public void onPreviewNativeEvent(NativePreviewEvent event) {
          if (event.getTypeInt() == Event.ONCLICK) {
            Element targetElement = Element.as(
              event.getNativeEvent().getEventTarget()
            );
            // SWC-5812: SRC has components that apply this special CSS class, and expect the app to look for these events and handle appropriately.
            // When the class name is undefined, targetElement.getClassName() still returns an object where isEmpty is false and is not equal to null.
            boolean isSRCSignInClass = false;
            try {
              isSRCSignInClass =
                targetElement.hasClassName("SRC-SIGN-IN-CLASS") &&
                !ginInjector.getAuthenticationController().isLoggedIn();
            } catch (Exception e) {
              // SWC-6243: log the error if it is not the known problem of finding the className
              if (!e.getMessage().contains("indexOf")) {
                synapseJSNIUtils.consoleError(e.getMessage());
              }
            }
            try {
              if (isSRCSignInClass) {
                gotoLoginPage();
              } else {
                if (targetElement.hasAttribute("href")) {
                  String href = targetElement.getAttribute("href");
                  String target = targetElement.getAttribute("target");
                  if (target == null || target.equals("_self")) {
                    boolean handled = handleRelativePathClick(href);
                    if (handled) {
                      event.cancel();
                    }
                  }
                }
              }
            } catch (Exception e) {
              synapseJSNIUtils.consoleError(e.getMessage());
            }
          }
        }
      }
    );
    String showInUTC = cookieProvider.getCookie(SHOW_DATETIME_IN_UTC);
    if (showInUTC != null) {
      setShowUTCTime(Boolean.parseBoolean(showInUTC));
    }
    if (finalCallback != null) {
      finalCallback.invoke();
    }
  }

  @Override
  public void gotoLoginPage() {
    //tell One Sage to return to the current url
    Date twoHoursFromNow = new Date();
    twoHoursFromNow.setTime(twoHoursFromNow.getTime() + (2 * 60 * 60 * 1000));

    String returnUrl = gwt.getCurrentURL();
    String lastPlacePath = sessionStorage.getItem(
      GlobalApplicationStateImpl.LAST_PLACE
    );
    if (getCurrentPlace() instanceof LoginPlace && lastPlacePath != null) {
      // if at the LoginPlace, redirect to the current last place after login
      returnUrl = gwt.getHostPageBaseURL() + lastPlacePath;
    }
    cookieProvider.setCookie(
      ONESAGE_REDIRECT_COOKIE_KEY,
      returnUrl,
      twoHoursFromNow
    );
    // SWC-6533: Sending all to One Sage for login
    gwt.assignThisWindowWith(oneSageUtils.getOneSageURL());
  }

  @Override
  public boolean handleRelativePathClick(String href) {
    String placeToken = StringUtils.getGWTPlaceTokenFromURL(href);
    if (placeToken != null) {
      AppPlaceHistoryMapper appPlaceHistoryMapper = getAppPlaceHistoryMapper();
      Place newPlace = appPlaceHistoryMapper.getPlace(placeToken);
      if (newPlace != null) {
        getPlaceChanger().goTo(newPlace);
        return true;
      }
    }
    return false;
  }

  @Override
  public void navigateFromReact(String path, boolean replace) {
    String placeToken = StringUtils.getGWTPlaceTokenFromURL(path);
    Place place = placeToken == null
      ? null
      : getAppPlaceHistoryMapper().getPlace(placeToken);
    if (place == null) {
      gwt.assignThisWindowWith(path);
    } else if (replace) {
      replaceCurrentPlace(place);
    } else {
      // Not getPlaceChanger(), which reloads the page for the place already shown. A push from React to that place
      // changes only the query string, e.g. clearing a filter (places made from the URL's path have none).
      placeController.goTo(place);
      boolean isShowingPlace = place.equals(placeController.getWhere());
      if (isShowingPlace) {
        // GWT writes the place's token, which keeps the URL's query string when the token has none; a push that
        // removes the query string must still remove it. Not shown: the user chose to stay.
        gwt.pushItem(getAppPlaceHistoryMapper().getToken(place));
      }
    }
  }

  @Override
  public void back() {
    view.back();
  }

  @Override
  public boolean isShowingVersionAlert() {
    return isShowingVersionAlert;
  }

  @Override
  public void synchronizeReactContextWithGlobalStore() {
    ContextUtils.setGlobalContext(
      ginInjector.getReactContextPropsProvider().getJsInteropContextProps()
    );
  }
}
