package org.example.sbdemoc.view.model;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 内联 SVG / CSS 图表所需的数据结构（分工三 · M3）。
 *
 * <p>页面上的折线图、柱状图、环形图全部用内联 SVG 与 CSS 绘制，不引外部图表库，
 * 所以坐标、路径、渐变都要在服务端算好再交给 Thymeleaf。
 * 这里集中存放算法，模板只负责 th:attr 绑定。</p>
 */
public class ChartData {

    /** 绘图区：与模板 svg viewBox="0 0 680 240" 保持一致 */
    private static final double X_START = 46;
    private static final double X_END = 662;
    private static final double Y_BASE = 200;
    private static final double Y_TOP = 40;

    /** 折线上的一个点 */
    @Data
    public static class Dot implements Serializable {
        private static final long serialVersionUID = 1L;
        private double x;
        private double y;
        /** 数值标签的 y（点在线上方） */
        private double labelY;
        /** 横轴日期的 y */
        private double axisY;
        private String label;
        /** 相对峰值的百分比，用于横向条形宽度 */
        private double value;
    }

    /** 折线图：area 是填充路径，points 是 polyline 坐标串 */
    @Data
    public static class Trend implements Serializable {
        private static final long serialVersionUID = 1L;
        private String area;
        private String points;
        private List<Dot> dots = new ArrayList<>();
        private BigDecimal max = BigDecimal.ZERO;
    }

    /** 横向条形图的单行 */
    @Data
    public static class Bar implements Serializable {
        private static final long serialVersionUID = 1L;
        private String name;
        private BigDecimal value = BigDecimal.ZERO;
        /** 相对峰值的百分比，直接写进 style 的 width */
        private double pct;
    }

    /** 环形图图例的一行 */
    @Data
    public static class Legend implements Serializable {
        private static final long serialVersionUID = 1L;
        private String name;
        private long amount;
        private String color;
        private double pct;
    }

    /** 环形图：gradient 是 conic-gradient 取值 */
    @Data
    public static class Donut implements Serializable {
        private static final long serialVersionUID = 1L;
        private String gradient;
        private long total;
        private List<Legend> legend = new ArrayList<>();
    }

    /* ------------------------------------------------------------------ */

    /**
     * 生成折线图数据。
     *
     * @param labels 横轴标签，如 12-01
     * @param values 每个点的数值
     */
    public static Trend trend(List<String> labels, List<BigDecimal> values) {
        Trend t = new Trend();
        int n = labels == null ? 0 : labels.size();
        if (n == 0) {
            t.setArea("M46 200 L662 200 Z");
            t.setPoints("");
            return t;
        }

        BigDecimal max = BigDecimal.ZERO;
        for (BigDecimal v : values) {
            if (v != null && v.compareTo(max) > 0) {
                max = v;
            }
        }
        // 全为 0 时给一个基线，避免除零，同时让折线贴着底部
        BigDecimal scale = max.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ONE : max;
        t.setMax(max);

        StringBuilder points = new StringBuilder();
        StringBuilder area = new StringBuilder();
        double step = n == 1 ? 0 : (X_END - X_START) / (n - 1);

        for (int i = 0; i < n; i++) {
            double x = X_START + step * i;
            BigDecimal v = values.get(i) == null ? BigDecimal.ZERO : values.get(i);
            double ratio = v.doubleValue() / scale.doubleValue();
            double y = Y_BASE - ratio * (Y_BASE - Y_TOP);
            y = Math.max(Y_TOP, Math.min(Y_BASE, y));

            Dot d = new Dot();
            d.setX(round(x));
            d.setY(round(y));
            d.setLabelY(round(y - 12));
            d.setAxisY(220);
            d.setLabel(labels.get(i));
            d.setValue(round(ratio * 100));
            t.getDots().add(d);

            if (i > 0) {
                points.append(' ');
                area.append(" L");
            } else {
                area.append("M");
            }
            points.append(d.getX()).append(',').append(d.getY());
            area.append(d.getX()).append(' ').append(d.getY());
        }

        area.append(" L").append(round(X_END)).append(" ").append((int) Y_BASE);
        area.append(" L").append(round(X_START)).append(" ").append((int) Y_BASE).append(" Z");

        t.setPoints(points.toString());
        t.setArea(area.toString());
        return t;
    }

    /** 横向条形：按相对峰值算百分比，第一项最长为 100% */
    public static List<Bar> bars(List<String> names, List<BigDecimal> values) {
        List<Bar> list = new ArrayList<>();
        if (names == null || names.isEmpty()) {
            return list;
        }
        BigDecimal max = BigDecimal.ZERO;
        for (BigDecimal v : values) {
            if (v != null && v.compareTo(max) > 0) {
                max = v;
            }
        }
        if (max.compareTo(BigDecimal.ZERO) == 0) {
            max = BigDecimal.ONE;
        }
        for (int i = 0; i < names.size(); i++) {
            Bar b = new Bar();
            b.setName(names.get(i));
            b.setValue(values.get(i) == null ? BigDecimal.ZERO : values.get(i));
            b.setPct(round(b.getValue().doubleValue() / max.doubleValue() * 100));
            list.add(b);
        }
        return list;
    }

    /**
     * 环形图：按状态单量生成 conic-gradient 与图例。
     *
     * @param names  状态英文码（模板用 @dict.booking 转中文）
     * @param counts 各状态单量
     * @param colors 与 names 一一对应的颜色
     */
    public static Donut donut(List<String> names, List<Long> counts, List<String> colors) {
        Donut donut = new Donut();
        long total = 0;
        for (Long c : counts) {
            total += c == null ? 0 : c;
        }
        donut.setTotal(total);

        if (total == 0) {
            donut.setGradient("#e8eef8 0% 100%");
            return donut;
        }

        StringBuilder gradient = new StringBuilder("conic-gradient(");
        double cursor = 0;
        for (int i = 0; i < names.size(); i++) {
            long c = counts.get(i) == null ? 0 : counts.get(i);
            double pct = c * 100.0 / total;
            Legend lg = new Legend();
            lg.setName(names.get(i));
            lg.setAmount(c);
            lg.setColor(colors.get(i));
            lg.setPct(round(pct));
            donut.getLegend().add(lg);

            if (i > 0) {
                gradient.append(", ");
            }
            gradient.append(colors.get(i)).append(' ')
                    .append(round(cursor)).append("% ")
                    .append(round(cursor + pct)).append('%');
            cursor += pct;
        }
        gradient.append(')');
        donut.setGradient(gradient.toString());
        return donut;
    }

    /** 百分比保留一位小数，宽度写进 style 更稳 */
    public static double round(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }
}