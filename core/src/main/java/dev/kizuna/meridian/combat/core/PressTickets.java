package dev.kizuna.meridian.combat.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

/**
 * 替附属发出的每一次按键记一张票，等服务端的施放状态副本说明它起手了还是被拒了；一直没有回音的按超时算没放出来。
 * 只用来让连招这类「一式出完再发下一式」的调用方知道该不该接着发，不参与任何判定。时钟由调用方给，单测用假时钟。
 */
public final class PressTickets {
    public static final long DEFAULT_TIMEOUT_MILLIS = 1500;
    public static final long MIN_TIMEOUT_MILLIS = 200;
    public static final long MAX_TIMEOUT_MILLIS = 10_000;

    public enum Outcome { STARTED, REJECTED, TIMED_OUT }

    /** 一张票的结果；被拒时 reason 是功法库给的失败原因名，其余为空串。 */
    public record Result(long ticket, String techniqueId, Outcome outcome, String reason) { }

    private record Pending(long ticket, String techniqueId, long deadlineMillis) { }

    private final LinkedList<Pending> pending = new LinkedList<>();
    private long timeoutMillis = DEFAULT_TIMEOUT_MILLIS;
    private long nextTicket = 1;

    public void timeout(long millis) {
        // 超时可配置但有界，太短会把还在路上的回音当成失败，太长会让连招卡住。
        if (millis < MIN_TIMEOUT_MILLIS || millis > MAX_TIMEOUT_MILLIS) {
            throw new IllegalArgumentException("按键回音超时超出范围");
        }
        timeoutMillis = millis;
    }

    public long issue(String techniqueId, long nowMillis) {
        // 每次发包前登记，票号在本客户端进程内单调递增，不复用。
        CombatIds.validateTechnique(techniqueId);
        long ticket = nextTicket++;
        pending.addLast(new Pending(ticket, techniqueId, nowMillis + timeoutMillis));
        return ticket;
    }

    public List<Result> started(String techniqueId) {
        // 起手的是最早一张同式的票；别的式起手（玩家手按的）不动票。
        return resolve(techniqueId, Outcome.STARTED, "");
    }

    public List<Result> rejected(String techniqueId, String reason) {
        // 被拒同样只结最早一张同式的票。
        return resolve(techniqueId, Outcome.REJECTED, reason);
    }

    public List<Result> expire(long nowMillis) {
        // 到了期限还没回音的票按没放出来结掉，按登记顺序返回。
        var results = new ArrayList<Result>();
        Iterator<Pending> iterator = pending.iterator();
        while (iterator.hasNext()) {
            Pending entry = iterator.next();
            if (nowMillis >= entry.deadlineMillis()) {
                iterator.remove();
                results.add(new Result(entry.ticket(), entry.techniqueId(), Outcome.TIMED_OUT, ""));
            }
        }
        return results;
    }

    public void clear() {
        // 断线、退出架势时丢掉所有未结的票，不再通报。
        pending.clear();
    }

    public boolean waiting() {
        // 还有没结的票。
        return !pending.isEmpty();
    }

    private List<Result> resolve(String techniqueId, Outcome outcome, String reason) {
        // 同一式连发多张时按先后一一对应。
        Iterator<Pending> iterator = pending.iterator();
        while (iterator.hasNext()) {
            Pending entry = iterator.next();
            if (entry.techniqueId().equals(techniqueId)) {
                iterator.remove();
                return List.of(new Result(entry.ticket(), techniqueId, outcome, reason));
            }
        }
        return List.of();
    }
}
