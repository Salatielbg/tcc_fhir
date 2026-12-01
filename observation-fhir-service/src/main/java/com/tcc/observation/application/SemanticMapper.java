package com.tcc.observation.application;

import com.jayway.jsonpath.JsonPath;
import org.springframework.stereotype.Component;

@Component
public class SemanticMapper {

    public String extractString(String json, String path) {
        try {
            Object obj = JsonPath.read(json, path);
            return obj != null ? String.valueOf(obj) : null;
        } catch (Exception e) {
            return null;
        }
    }
    
    public Double extractDouble(String json, String path) {
        try {
            Object obj = JsonPath.read(json, path);
            if (obj instanceof Number) {
                return ((Number) obj).doubleValue();
            } else if (obj instanceof String) {
                return Double.parseDouble((String) obj);
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
