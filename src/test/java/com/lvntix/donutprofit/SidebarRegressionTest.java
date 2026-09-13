package com.lvntix.donutprofit;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SidebarRegressionTest {
    private void detected(java.util.Optional<BigDecimal> value) { assertTrue(value.isPresent()); assertEquals(0, new BigDecimal("60800000").compareTo(value.get())); }
    @Test void literalBalanceWithSpace() { detected(Money.parse("$ 60.8M")); }
    @Test void exactReportedSidebar() { detected(ScoreboardBalanceParser.find(List.of("lvntix", "$ 60.8M", "1.6K", "64", "44", "15d 10h"))); }
    @Test void resourcePackIconBeforeMoney() {
        String text = "\uE001 $ 60.8M";
        assertTrue(Money.parse(text).isEmpty(), "Old strict-money path fails on the icon");
        detected(ScoreboardBalanceParser.find(List.of(text)));
    }
    @Test void decorativeBordersAndLegacyColors() { detected(ScoreboardBalanceParser.find(List.of("§a│ §f$ 60.8M §r│"))); }
    @Test void separateRightHandMoneyColumn() {
        assertTrue(Money.parse("\uE001 $ 60.8M").isEmpty());
        detected(ScoreboardBalanceParser.analyzeRows(List.of(new ScoreboardBalanceParser.Row("\uE001", "$ 60.8M"))).balance());
    }
    @Test void ownerNameDoesNotPolluteRightColumn() { detected(ScoreboardBalanceParser.analyzeRows(List.of(new ScoreboardBalanceParser.Row("lvntix", "$ 60.8M"))).balance()); }
    @Test void currencySignAndNumberInSeparateColumns() { detected(ScoreboardBalanceParser.analyzeRows(List.of(new ScoreboardBalanceParser.Row("$ ", "60.8M"))).balance()); }
    @Test void labelledColumns() { detected(ScoreboardBalanceParser.analyzeRows(List.of(new ScoreboardBalanceParser.Row("Balance:", "$ 60.8M"))).balance()); }
    @Test void noFakeZeroOrBareNumericScore() { assertTrue(ScoreboardBalanceParser.analyzeRows(List.of(new ScoreboardBalanceParser.Row("Kills", "64"))).balance().isEmpty()); }
    @Test void conflictingColumnsStillRejected() { assertTrue(ScoreboardBalanceParser.analyzeRows(List.of(new ScoreboardBalanceParser.Row("$60.8M", "$371M"))).balance().isEmpty()); }
    @Test void signsAndMalformedAmountsNotStripped() {
        assertTrue(ScoreboardBalanceParser.find(List.of("\uE001 -$60.8M")).isEmpty());
        assertTrue(ScoreboardBalanceParser.find(List.of("\uE001 $60.8.2M")).isEmpty());
    }
    @Test void diagnosticsExplainRejectedCurrency() {
        var result = ScoreboardBalanceParser.analyze(List.of("$60.8oops"));
        assertTrue(result.balance().isEmpty()); assertTrue(result.details().getFirst().contains("malformed"));
    }
}
