package com.tcc.patient.application;

import com.jayway.jsonpath.JsonPath;
import com.tcc.patient.infrastructure.MappingProperties;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

@Component
public class SemanticMapper {

    private final MappingProperties mappingProperties;

    public SemanticMapper(MappingProperties mappingProperties) {
        this.mappingProperties = mappingProperties;
    }

    public String extractString(String json, String path) {
        try {
            return JsonPath.read(json, path);
        } catch (Exception e) {
            return null;
        }
    }
    
    public Date extractDate(String json, String path, String format) {
        String dateStr = extractString(json, path);
        if (dateStr == null) return null;
        
        try {
            SimpleDateFormat sdf = new SimpleDateFormat(format);
            return sdf.parse(dateStr);
        } catch (ParseException e) {
            return null;
        }
    }

    public MappingProperties getRules() {
        return mappingProperties;
    }
}
