package org.sagebionetworks.web.client.place;

import com.google.gwt.place.shared.Place;
import com.google.gwt.place.shared.PlaceTokenizer;
import com.google.gwt.place.shared.Prefix;

public class DataAccessManagementPlace
  extends Place
  implements ReactRoutedPlace {

  String token;

  public DataAccessManagementPlace(String token) {
    this.token = token;
  }

  @Override
  public String getReactFeatureRoot() {
    return ReactRoutedPlace.firstSegment(token);
  }

  public String toToken() {
    return token;
  }

  @Prefix("DataAccessManagement")
  public static class Tokenizer
    implements PlaceTokenizer<DataAccessManagementPlace> {

    @Override
    public String getToken(DataAccessManagementPlace place) {
      return place.toToken();
    }

    @Override
    public DataAccessManagementPlace getPlace(String token) {
      return new DataAccessManagementPlace(token);
    }
  }
}
