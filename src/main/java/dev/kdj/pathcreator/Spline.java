package dev.kdj.pathcreator;

import java.util.ArrayList;
import java.util.List;

/** Cardinal spline through the control points. No Minecraft types, so it can be tested alone. */
public final class Spline {
    public static final class Point {
        public double x, y, z;
        /** 0 = sharp corner, 1 = normal, 2 = very round. */
        public double round = 1.0;
        public Point(double x, double y, double z) { this.x = x; this.y = y; this.z = z; }
    }

    /** A sample on the line. segment = index of the control point before it. */
    public record Sample(double x, double y, double z, int segment) {}

    private Spline() {}

    /** Samples roughly every {@code step} blocks. curve scales every bend (0 = straight lines). */
    public static List<Sample> sample(List<Point> p, double curve, double step) {
        List<Sample> out = new ArrayList<>();
        for (int i = 0; i + 1 < p.size(); i++) {
            Point a = p.get(Math.max(0, i - 1)), b = p.get(i), c = p.get(i + 1), d = p.get(Math.min(p.size() - 1, i + 2));
            double t1 = 0.5 * curve * b.round, t2 = 0.5 * curve * c.round;
            int n = Math.max(1, (int) Math.ceil(Math.hypot(c.x - b.x, c.z - b.z) / step));
            for (int k = 0; k < n; k++) {
                double t = (double) k / n;
                out.add(new Sample(hermite(b.x, c.x, (c.x - a.x) * t1, (d.x - b.x) * t2, t),
                        b.y + (c.y - b.y) * t,
                        hermite(b.z, c.z, (c.z - a.z) * t1, (d.z - b.z) * t2, t), i));
            }
        }
        if (!p.isEmpty()) {
            Point e = p.get(p.size() - 1);
            out.add(new Sample(e.x, e.y, e.z, Math.max(0, p.size() - 2)));
        }
        return out;
    }

    private static double hermite(double p0, double p1, double m0, double m1, double t) {
        double t2 = t * t, t3 = t2 * t;
        return (2 * t3 - 3 * t2 + 1) * p0 + (t3 - 2 * t2 + t) * m0 + (-2 * t3 + 3 * t2) * p1 + (t3 - t2) * m1;
    }

    public static double length(List<Sample> s) {
        double total = 0;
        for (int i = 1; i < s.size(); i++) total += Math.hypot(s.get(i).x - s.get(i - 1).x, s.get(i).z - s.get(i - 1).z);
        return total;
    }

    /** Heights in half blocks, limited so neighbouring samples differ by at most maxStep. Only ever raises. */
    public static void limitSlope(int[] h, int maxStep) {
        for (int i = 1; i < h.length; i++) h[i] = Math.max(h[i], h[i - 1] - maxStep);
        for (int i = h.length - 2; i >= 0; i--) h[i] = Math.max(h[i], h[i + 1] - maxStep);
    }
}
