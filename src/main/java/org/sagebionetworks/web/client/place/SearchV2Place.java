package org.sagebionetworks.web.client.place;

import com.google.gwt.place.shared.Place;
import com.google.gwt.place.shared.PlaceTokenizer;
import com.google.gwt.place.shared.Prefix;

public class SearchV2Place extends Place implements ReactRoutedPlace {

  public static final String QUERY = "query";

  private String token;

  public SearchV2Place(String token) {
    this.token = token;
  }

  @Override
  public String getReactFeatureRoot() {
    // Search keeps its query in the URL's search params; a new query is navigation inside the search page.
    return ReactRoutedPlace.firstSegment(token);
  }

  @Prefix("SearchV2")
  public static class Tokenizer implements PlaceTokenizer<SearchV2Place> {

    @Override
    public String getToken(SearchV2Place place) {
      return place.token;
    }

    @Override
    public SearchV2Place getPlace(String token) {
      return new SearchV2Place(token);
    }
  }
}
