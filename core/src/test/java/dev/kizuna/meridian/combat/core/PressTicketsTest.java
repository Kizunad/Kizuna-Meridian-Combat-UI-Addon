package dev.kizuna.meridian.combat.core;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** 附属按键的票：起手、被拒、超时各自结票，同式多张按先后对应；时钟全由测试给。 */
public final class PressTicketsTest {
    private static final String STEP = "sample:step";
    private static final String PALM = "sample:palm";
    private static final long START = 1_000;
    private static final long SHORT_TIMEOUT = 300;

    @Test
    public void startedResolvesOldestTicketOfTheSameTechnique() {
        // 两张同式的票，第一次起手只结第一张。
        var tickets = new PressTickets();
        long first = tickets.issue(STEP, START);
        long second = tickets.issue(STEP, START + 1);
        var results = tickets.started(STEP);
        assertEquals(List.of(new PressTickets.Result(first, STEP, PressTickets.Outcome.STARTED, "")), results);
        assertTrue(tickets.waiting());
        assertEquals(second, tickets.started(STEP).getFirst().ticket());
        assertFalse(tickets.waiting());
    }

    @Test
    public void otherTechniqueStartingLeavesTicketsAlone() {
        // 玩家手按的别的式起手，不结附属的票。
        var tickets = new PressTickets();
        tickets.issue(STEP, START);
        assertEquals(List.of(), tickets.started(PALM));
        assertTrue(tickets.waiting());
    }

    @Test
    public void rejectionCarriesReason() {
        // 被拒带回功法库的失败原因名。
        var tickets = new PressTickets();
        long ticket = tickets.issue(STEP, START);
        var result = tickets.rejected(STEP, "ON_COOLDOWN").getFirst();
        assertEquals(new PressTickets.Result(ticket, STEP, PressTickets.Outcome.REJECTED, "ON_COOLDOWN"), result);
    }

    @Test
    public void silentTicketsTimeOutInIssueOrder() {
        // 没有回音的票到期才结，期限前一毫秒不结。
        var tickets = new PressTickets();
        tickets.timeout(SHORT_TIMEOUT);
        long first = tickets.issue(STEP, START);
        long second = tickets.issue(PALM, START);
        assertEquals(List.of(), tickets.expire(START + SHORT_TIMEOUT - 1));
        var expired = tickets.expire(START + SHORT_TIMEOUT);
        assertEquals(List.of(first, second), expired.stream().map(PressTickets.Result::ticket).toList());
        assertTrue(expired.stream().allMatch(result -> result.outcome() == PressTickets.Outcome.TIMED_OUT));
    }

    @Test
    public void clearDropsEverythingWithoutReporting() {
        // 断线后旧票不再通报。
        var tickets = new PressTickets();
        tickets.issue(STEP, START);
        tickets.clear();
        assertEquals(List.of(), tickets.expire(Long.MAX_VALUE));
    }

    @Test
    public void timeoutIsBounded() {
        // 太短会误判、太长会卡住，越界直接拒绝。
        var tickets = new PressTickets();
        assertThrows(IllegalArgumentException.class, () -> tickets.timeout(PressTickets.MIN_TIMEOUT_MILLIS - 1));
        assertThrows(IllegalArgumentException.class, () -> tickets.timeout(PressTickets.MAX_TIMEOUT_MILLIS + 1));
    }
}
