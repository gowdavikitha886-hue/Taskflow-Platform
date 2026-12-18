package com.scheduler.util;

import org.quartz.CronExpression;
import java.text.ParseException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

public class CronUtils {
    public static boolean isValid(String cron) {
        if (cron == null || cron.trim().isEmpty()) return false;
        try {
            String normalized = normalize(cron);
            return CronExpression.isValidExpression(normalized);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Accepts common 5-field Unix cron (min hour dom month dow) and converts to Quartz 6-field cron.
     * Also accepts Quartz 6/7-field cron as-is (with minor DOM/DOW conflict fix).
     */
    public static String normalize(String cron) {
        String c = cron.trim().replaceAll("\\s+", " ");
        String[] parts = c.split(" ");
        if (parts.length == 5) {
            String min = parts[0];
            String hour = parts[1];
            String dom = parts[2];
            String mon = parts[3];
            String dow = parts[4];

            // Quartz requires one of DOM/DOW to be '?'
            if (isWildcard(dom) && isWildcard(dow)) {
                dow = "?";
            } else if (isWildcard(dom) && !isWildcard(dow)) {
                dom = "?";
                dow = mapDow(dow);
            } else if (!isWildcard(dom) && isWildcard(dow)) {
                dow = "?";
            } else {
                // both specific - Quartz doesn't like both; prefer DOM
                dow = "?";
            }
            return "0 " + min + " " + hour + " " + dom + " " + mon + " " + dow;
        }
        if (parts.length == 6 || parts.length == 7) {
            // Quartz format already; fix DOM/DOW wildcard conflict
            String dom = parts[3];
            String dow = parts[5];
            if (isWildcard(dom) && isWildcard(dow)) {
                parts[5] = "?";
                return String.join(" ", parts);
            }
            return c;
        }
        return c;
    }

    private static boolean isWildcard(String v) {
        return "*".equals(v) || "?".equals(v);
    }

    /**
     * Map Unix DOW (0/7=Sun,1=Mon..6=Sat) to Quartz DOW (1=Sun,2=Mon..7=Sat).
     * Leaves names/ranges/steps that already look like Quartz-compatible values.
     */
    private static String mapDow(String dow) {
        if (dow == null) return "?";
        String d = dow.trim();
        if ("*".equals(d) || "?".equals(d)) return d;
        // if it contains letters (MON, TUE, etc.) assume Quartz-compatible
        if (d.matches(".*[A-Za-z].*")) return d.toUpperCase();
        // simple numeric
        if (d.matches("\\d")) {
            return String.valueOf(mapDowNumber(Integer.parseInt(d)));
        }
        // list/range/step like 1-5, 1,3,5, */2
        if (d.contains("-")) {
            String[] rr = d.split("-", 2);
            if (rr.length == 2 && rr[0].matches("\\d") && rr[1].matches("\\d")) {
                return mapDowNumber(Integer.parseInt(rr[0])) + "-" + mapDowNumber(Integer.parseInt(rr[1]));
            }
        }
        if (d.contains(",")) {
            String[] items = d.split(",");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < items.length; i++) {
                if (i > 0) sb.append(",");
                String it = items[i].trim();
                if (it.matches("\\d")) sb.append(mapDowNumber(Integer.parseInt(it)));
                else sb.append(it);
            }
            return sb.toString();
        }
        // step like */2 - keep as-is (every N days of week is rare but pass through)
        return d;
    }

    private static int mapDowNumber(int unix) {
        // Unix: 0=Sun,1=Mon,2=Tue,3=Wed,4=Thu,5=Fri,6=Sat,7=Sun
        // Quartz: 1=Sun,2=Mon,3=Tue,4=Wed,5=Thu,6=Fri,7=Sat
        if (unix == 0 || unix == 7) return 1; // Sun
        if (unix >= 1 && unix <= 6) return unix + 1;
        return unix; // fallback
    }

    public static LocalDateTime nextExecution(String cron) {
        try {
            CronExpression expr = new CronExpression(normalize(cron));
            Date next = expr.getNextValidTimeAfter(new Date());
            return next == null ? null : LocalDateTime.ofInstant(next.toInstant(), ZoneId.systemDefault());
        } catch (ParseException e) {
            return null;
        }
    }

    public static String describe(String cron) {
        if (cron == null || cron.trim().isEmpty()) return "Invalid cron expression";
        String c = cron.trim().replaceAll("\\s+", " ");
        String[] p = c.split(" ");
        // handle 5-field input
        if (p.length == 5) {
            String min = p[0], hour = p[1], dom = p[2], mon = p[3], dow = p[4];
            if (c.equals("*/5 * * * *")) return "Every 5 minutes";
            if (c.equals("0 * * * *")) return "Every hour";
            if (min.startsWith("*/") && hour.equals("*") && dom.equals("*") && mon.equals("*") && dow.equals("*"))
                return "Every " + min.substring(2) + " minutes";
            if (min.equals("0") && hour.startsWith("*/") && dom.equals("*") && mon.equals("*") && dow.equals("*"))
                return "Every " + hour.substring(2) + " hours";
            if (!min.equals("*") && !hour.equals("*") && dom.equals("*") && mon.equals("*") && dow.equals("*"))
                return String.format("Daily at %02d:%02d", safeInt(hour), safeInt(min));
            if (!min.equals("*") && !hour.equals("*") && dom.equals("*") && mon.equals("*") && dow.equals("1"))
                return String.format("Every Monday at %02d:%02d", safeInt(hour), safeInt(min));
            if (!min.equals("*") && !hour.equals("*") && dom.equals("1") && mon.equals("*") && dow.equals("*"))
                return String.format("First day of every month at %02d:%02d", safeInt(hour), safeInt(min));
        }
        if (!isValid(cron)) return "Invalid cron expression";
        return "Custom schedule: " + cron;
    }

    private static int safeInt(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }
}
