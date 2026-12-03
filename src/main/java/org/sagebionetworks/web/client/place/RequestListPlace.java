package org.sagebionetworks.web.client.place;

import com.google.gwt.place.shared.Place;
import com.google.gwt.place.shared.PlaceTokenizer;
import com.google.gwt.place.shared.Prefix;

/**
 * Your Request List: the items collected from anywhere in Synapse, and one flow that completes
 * every access requirement at the end. Reached at /RequestList:0.
 */
public class RequestListPlace extends Place {

  private String token;

  public RequestListPlace(String token) {
    this.token = token;
  }

  public String toToken() {
    return token;
  }

  @Prefix("RequestList")
  public static class Tokenizer implements PlaceTokenizer<RequestListPlace> {

    @Override
    public String getToken(RequestListPlace place) {
      return place.toToken();
    }

    @Override
    public RequestListPlace getPlace(String token) {
      return new RequestListPlace(token);
    }
  }
}
