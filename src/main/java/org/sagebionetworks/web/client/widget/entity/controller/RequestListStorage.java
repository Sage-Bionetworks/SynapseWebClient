package org.sagebionetworks.web.client.widget.entity.controller;

import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.i18n.client.TimeZone;
import com.google.gwt.json.client.JSONArray;
import com.google.gwt.json.client.JSONNumber;
import com.google.gwt.json.client.JSONObject;
import com.google.gwt.json.client.JSONParser;
import com.google.gwt.json.client.JSONString;
import com.google.gwt.json.client.JSONValue;
import com.google.gwt.storage.client.Storage;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Writes an entity into the signed-in user's Request List, which the React page
 * (synapse-react-client, components/RequestList) reads. The list lives in this browser only.
 *
 * Storage contract, shared with RequestListStore.ts:
 *   key    synapse.requestList.<ownerId>
 *   value  {"version":1,"items":[{"id":"syn123","type":"ENTITY","entityType":"...","name":"...","addedOn":"..."}]}
 *
 * Signing out clears local storage (AuthenticationControllerImpl.clearLocalStorage); the lists are
 * kept across that, one per user, with snapshot() and restore().
 */
public class RequestListStorage {

  public static final String KEY_PREFIX = "synapse.requestList.";
  public static final int VERSION = 1;

  /**
   * @return true when the entity was added, false when it was already in the list or the list
   *         cannot be written (no storage, nobody signed in)
   */
  public static boolean add(
    String ownerId,
    String entityId,
    String name,
    String concreteType
  ) {
    Storage storage = Storage.getLocalStorageIfSupported();
    if (storage == null || ownerId == null || entityId == null) {
      return false;
    }
    String key = KEY_PREFIX + ownerId;
    JSONArray items = readItems(storage.getItem(key));
    for (int i = 0; i < items.size(); i++) {
      JSONObject item = items.get(i).isObject();
      if (item == null || item.get("id") == null) {
        continue;
      }
      JSONString id = item.get("id").isString();
      if (id != null && entityId.equals(id.stringValue())) {
        return false;
      }
    }
    JSONObject item = new JSONObject();
    item.put("id", new JSONString(entityId));
    item.put("type", new JSONString("ENTITY"));
    if (concreteType != null) {
      item.put("entityType", new JSONString(concreteType));
    }
    if (name != null) {
      item.put("name", new JSONString(name));
    }
    item.put("addedOn", new JSONString(nowIso8601()));
    items.set(items.size(), item);

    JSONObject doc = new JSONObject();
    doc.put("version", new JSONNumber(VERSION));
    doc.put("items", items);
    storage.setItem(key, doc.toString());
    return true;
  }

  /** Every user's list in this browser, raw, keyed by storage key. */
  public static Map<String, String> snapshot() {
    Map<String, String> lists = new HashMap<String, String>();
    Storage storage = Storage.getLocalStorageIfSupported();
    if (storage == null) {
      return lists;
    }
    for (int i = 0; i < storage.getLength(); i++) {
      String key = storage.key(i);
      if (key != null && key.startsWith(KEY_PREFIX)) {
        lists.put(key, storage.getItem(key));
      }
    }
    return lists;
  }

  /** Puts the lists from snapshot() back, unchanged. */
  public static void restore(Map<String, String> lists) {
    Storage storage = Storage.getLocalStorageIfSupported();
    if (storage == null) {
      return;
    }
    for (Map.Entry<String, String> list : lists.entrySet()) {
      if (list.getValue() != null) {
        storage.setItem(list.getKey(), list.getValue());
      }
    }
  }

  private static JSONArray readItems(String raw) {
    if (raw == null || raw.isEmpty()) {
      return new JSONArray();
    }
    try {
      JSONValue parsed = JSONParser.parseStrict(raw);
      JSONObject doc = parsed.isObject();
      if (doc != null && doc.get("items") != null) {
        JSONArray items = doc.get("items").isArray();
        if (items != null) {
          return items;
        }
      }
    } catch (Exception e) {
      // unreadable: start a fresh list rather than fail the action
    }
    return new JSONArray();
  }

  private static String nowIso8601() {
    return DateTimeFormat
      .getFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
      .format(new Date(), TimeZone.createTimeZone(0));
  }
}
