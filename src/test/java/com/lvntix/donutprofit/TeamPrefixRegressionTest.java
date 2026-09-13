package com.lvntix.donutprofit;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class TeamPrefixRegressionTest {
    private void detected(java.util.Optional<BigDecimal> value) {
        assertTrue(value.isPresent()); assertEquals(0, new BigDecimal("44600000").compareTo(value.get()));
    }
    @ParameterizedTest
    @ValueSource(strings={"$ 44.6M", "§f$ 44.6M", "$ 44.6M§\u0080"})
    void reportedBalanceFormats(String value) { detected(ScoreboardBalanceParser.find(List.of(value))); }
    @ParameterizedTest
    @ValueSource(strings={"★ 1.7K", "🗡 64", "☠ 44", "⌚ 15d 11h"})
    void nonFinancialRowsRemainUnknown(String value) { assertTrue(ScoreboardBalanceParser.find(List.of(value)).isEmpty()); }
    @Test void prefixExcludesAllC1HiddenIdentifiers() {
        for (int id = 0x80; id <= 0x9f; id++) {
            String prefix = "§f$ 44.6M", rendered = prefix + "§" + (char)id;
            var row = ScoreboardBalanceParser.extractRow(prefix, "", rendered, "64");
            assertEquals(prefix, row.left()); assertEquals("", row.right());
            detected(ScoreboardBalanceParser.analyzeRows(List.of(row)).balance());
            detected(ScoreboardBalanceParser.find(List.of(rendered)));
        }
    }
    @Test void prefixAndSuffixTogetherFormPrimaryBalance() {
        var row = ScoreboardBalanceParser.extractRow("§f$ 44", ".6M", "§f$ 44§\u0080.6M", "0");
        detected(ScoreboardBalanceParser.analyzeRows(List.of(row)).balance());
    }
    @Test void hiddenOwnerCannotOverridePrimaryBalance() {
        var row = ScoreboardBalanceParser.extractRow("$ 44.6M", "", "$44.6M$999B", "$888B");
        detected(ScoreboardBalanceParser.analyzeRows(List.of(row)).balance());
    }
    @Test void incompleteTeamTextStillSupportsRenderedFallback() {
        var row = ScoreboardBalanceParser.extractRow("$ ", "M", "$ 44.6M§\u0081", "0");
        detected(ScoreboardBalanceParser.analyzeRows(List.of(row)).balance());
    }
    @Test void nonMoneyTeamsNeverUseBareScoresAsMoney() {
        var row = ScoreboardBalanceParser.extractRow("★ 1.7K", "", "★ 1.7K§\u0082", "44");
        assertTrue(ScoreboardBalanceParser.analyzeRows(List.of(row)).balance().isEmpty());
    }
}
