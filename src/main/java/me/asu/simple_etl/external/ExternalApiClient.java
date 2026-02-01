package me.asu.simple_etl.external;

import java.util.List;
import java.util.Map;

public interface ExternalApiClient {
    Map<String, EnrichData> batchGet(List<String> accountIds);
    EnrichData get(String accountId);
}