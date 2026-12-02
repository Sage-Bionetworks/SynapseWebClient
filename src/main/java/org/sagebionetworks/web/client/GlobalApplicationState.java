package org.sagebionetworks.web.client;

import com.google.gwt.place.shared.Place;
import com.google.gwt.user.client.rpc.AsyncCallback;
import elemental2.dom.FileList;
import java.util.List;
import org.sagebionetworks.repo.model.EntityHeader;
import org.sagebionetworks.web.client.mvp.AppPlaceHistoryMapper;
import org.sagebionetworks.web.client.utils.Callback;
import org.sagebionetworks.web.client.utils.CallbackP;
import org.sagebionetworks.web.client.widget.footer.VersionState;

public interface GlobalApplicationState {
  /** Configure SRC endpoint overrides. Must be called after SynapseProperties are loaded. */
  void initSRCEndpoints();

  public void init(final Callback c);

  /**
   * Gets the place changer for the application
   *
   * @return
   */
  public PlaceChanger getPlaceChanger();

  /**
   * Sets the place controller (should only be used in the onModuleLoad() method of Portal)
   *
   * @param placeController
   */
  public void setPlaceController(SynapsePlaceController placeController);

  /**
   * Holds the last visited place
   *
   * @return
   */
  public Place getLastPlace();

  /**
   * Go to the last visited place.
   */
  public void gotoLastPlace();

  /**
   * Go to the last visited place. Return to the given default place if no last place is available.
   *
   * @param defaultPlace
   */
  public void gotoLastPlace(Place defaultPlace);

  /**
   * Holds the last visited place. Return the given default place if no last place is available.
   *
   * @return
   */
  public Place getLastPlace(Place defaultPlace);

  /**
   * Sets the last visited place (should only used in the AppActivityMapper)
   *
   * @param lastPlace
   */
  public void setLastPlace(Place lastPlace);

  /**
   * Holds the current place
   *
   * @return
   */
  public Place getCurrentPlace();

  /**
   * Sets the App Place History Mapper
   *
   * @param appPlaceHistoryMapper
   */
  public void setAppPlaceHistoryMapper(
    AppPlaceHistoryMapper appPlaceHistoryMapper
  );

  /**
   * Gets the App Place History Mapper
   *
   * @return AppPlaceHistoryMapper
   */
  public AppPlaceHistoryMapper getAppPlaceHistoryMapper();

  public List<EntityHeader> getFavorites();

  public void setFavorites(List<EntityHeader> favorites);

  public void checkVersionCompatibility(AsyncCallback<VersionState> callback);

  public boolean isEditing();

  public void setIsEditing(boolean isEditing);

  /**
   * Subscribes to changes in the editing state. When `isEditing` changes, the provided callback will be invoked.
   *
   * @return a Runnable that can be used to unsubscribe from the changes.
   */
  public Runnable subscribeToIsEditingChange(Runnable callback);

  void clearLastPlace();

  /**
   * This method can be used to change the URL in the browser without reloading the page.
   *
   * @param currentPlace
   */
  public void pushCurrentPlace(Place targetPlace);

  /**
   * Listens for Back/Forward between two queries of a table, which only change the URL fragment.
   */
  public void initHashChangeHandler();

  public void refreshPage();

  void replaceCurrentPlace(Place targetPlace);

  void setShowUTCTime(boolean showUTC);

  boolean isShowingUTCTime();

  void initializeDropZone();

  void initializeToastContainer();

  void setDropZoneHandler(CallbackP<FileList> fileListCallback);

  void clearDropZoneHandler();

  /**
   * Programmatic equivalent to the user pressing the browser's 'back' button.
   */
  void back();

  /**
   * Navigates to a path on behalf of SRC's router. A push is a place change, so the current page is asked whether it
   * may stop (unsaved changes). A replace only rewrites the URL.
   */
  void navigateFromReact(String path, boolean replace);

  boolean isShowingVersionAlert();

  boolean handleRelativePathClick(String href);
  void gotoLoginPage();

  /**
   * Synchronizes the context retrieved in GWT with the global store that is passed to React components
   */
  void synchronizeReactContextWithGlobalStore();
}
