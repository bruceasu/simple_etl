package me.asu.simple_etl.step;

import java.util.Map;

public record Step(String name,
                   String type,
                   Map<String, Object> args,
                   StepOptions options) {}