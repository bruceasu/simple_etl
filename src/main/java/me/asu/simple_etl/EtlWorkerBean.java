package me.asu.simple_etl;

import java.util.Map;

public interface EtlWorkerBean  {
    long call(Map<String, Object> context) ;
}