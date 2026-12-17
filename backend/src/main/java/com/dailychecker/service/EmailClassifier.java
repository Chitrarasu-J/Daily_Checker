package com.dailychecker.service;

import com.dailychecker.entity.TrackerTable;
import java.util.Map;

public interface EmailClassifier {
    Map<String, Object> classifyAndExtract(TrackerTable tracker, GmailService.EmailMessage email, String geminiApiKey);

    String name();
}
