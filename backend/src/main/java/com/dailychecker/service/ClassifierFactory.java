package com.dailychecker.service;

import com.dailychecker.entity.User;
import org.springframework.stereotype.Component;

@Component
public class ClassifierFactory {
    private final GeminiEmailClassifier geminiEmailClassifier;
    private final RuleBasedEmailClassifier ruleBasedEmailClassifier;

    public ClassifierFactory(GeminiEmailClassifier geminiEmailClassifier, RuleBasedEmailClassifier ruleBasedEmailClassifier) {
        this.geminiEmailClassifier = geminiEmailClassifier;
        this.ruleBasedEmailClassifier = ruleBasedEmailClassifier;
    }

    public EmailClassifier getClassifier(User user) {
        if (user.getGeminiApiKey() != null && !user.getGeminiApiKey().isBlank()) {
            return geminiEmailClassifier;
        }
        return ruleBasedEmailClassifier;
    }

    public RuleBasedEmailClassifier getRuleBased() {
        return ruleBasedEmailClassifier;
    }
}
