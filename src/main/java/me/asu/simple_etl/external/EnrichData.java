package me.asu.simple_etl.external;

import java.util.Map;

public record EnrichData(String id,Map<String, Object> data) {}