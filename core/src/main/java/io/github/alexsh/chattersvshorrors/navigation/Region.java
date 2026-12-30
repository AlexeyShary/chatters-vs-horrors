package io.github.alexsh.chattersvshorrors.navigation;

import java.awt.geom.Area;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

final class Region {
    private final Path2D.Double path = new Path2D.Double();
    private final List<Line2D.Double> edges = new ArrayList<>();

    // Ellipses occur only on Collisions. Intersections use the unit disk, never a polygonal approximation.
    private final Point ellipseCenter;
    private final double rx, ry;

    private Region(Point center, double rx, double ry) {
        this.ellipseCenter = center;
        this.rx = rx;
        this.ry = ry;
    }

    static Region ellipse(double x, double y, double w, double h) {
        if (!(w > 0 && h > 0)) throw new IllegalArgumentException("Invalid ellipse");
        return new Region(new Point(x+w/2, y+h/2), w/2, h/2);
    }

    static Region rectangle(double x, double y, double w, double h) {
        if (!(w > 0 && h > 0)) throw new IllegalArgumentException("Invalid rectangle");
        return new Region(List.of(new Point(x,y), new Point(x+w,y), new Point(x+w,y+h), new Point(x,y+h)));
    }

    Region(List<Point> vertices) {
        ellipseCenter = null;
        rx = ry = 0;
        int n = vertices.size();
        if (n < 3) throw new IllegalArgumentException("Too few vertices");
        path.moveTo(vertices.getFirst().x(), vertices.getFirst().y());
        for (int i = 0; i < n; i++) {
            Point a = vertices.get(i), b = vertices.get((i+1)%n), c = vertices.get((i+2)%n);
            var edge = new Line2D.Double(a.x(), a.y(), b.x(), b.y());
            if (a.distance(b) == 0 || edge.ptSegDist(c.x(), c.y()) == 0
                || Line2D.ptSegDist(b.x(), b.y(), c.x(), c.y(), a.x(), a.y()) == 0)
                throw new IllegalArgumentException("Degenerate polygon edge");
            for (int j = 0; j < i-1; j++) {
                if (i == n-1 && j == 0) continue;
                if (edge.intersectsLine(edges.get(j))) throw new IllegalArgumentException("Self-intersecting polygon");
            }
            edges.add(edge);
            path.lineTo(b.x(), b.y());
        }
        path.closePath();
        if (new Area(path).isEmpty()) throw new IllegalArgumentException("Zero area");
    }

    boolean overlaps(Region other) {
        if (other.ellipseCenter != null) {
            var c = other.ellipseCenter;
            if (contains(c)) return true;
            for (var edge : edges) {
                if (Line2D.ptSegDistSq((edge.x1-c.x())/other.rx, (edge.y1-c.y())/other.ry,
                    (edge.x2-c.x())/other.rx, (edge.y2-c.y())/other.ry, 0, 0) < 1) return true;
            }
            return false;
        }
        if (ellipseCenter != null) return other.overlaps(this);
        var common = new Area(path);
        common.intersect(new Area(other.path));
        return !common.isEmpty();
    }

    boolean blocks(Point center) {
        if (ellipseCenter != null) {
            double x = Math.max(0, Math.abs(center.x()-ellipseCenter.x())-5)/rx;
            double y = Math.max(0, Math.abs(center.y()-ellipseCenter.y())-5)/ry;
            return x*x + y*y < 1;
        }
        return path.intersects(center.x()-5, center.y()-5, 10, 10);
    }

    boolean contains(Point p) {
        if (ellipseCenter != null) return Math.hypot((p.x()-ellipseCenter.x())/rx, (p.y()-ellipseCenter.y())/ry) <= 1;
        if (path.contains(p.x(), p.y())) return true;
        for (var edge : edges) if (edge.ptSegDist(p.x(), p.y()) < 1e-7) return true;
        return false;
    }

    // Test every interval between crossings, including narrow concave notches.
    boolean covers(Point a, Point b) {
        if (!contains(a) || !contains(b)) return false;
        double dx = b.x()-a.x(), dy = b.y()-a.y();
        var cuts = new ArrayList<>(List.of(0d, 1d));
        for (var e : edges) {
            double ex = e.x2-e.x1, ey = e.y2-e.y1;
            double det = dx*ey-dy*ex;
            if (det == 0 || !e.intersectsLine(a.x(), a.y(), b.x(), b.y())) continue;
            cuts.add(Math.clamp(((e.x1-a.x())*ey-(e.y1-a.y())*ex)/det, 0, 1));
        }
        cuts.sort(Double::compare);
        for (int i = 1; i < cuts.size(); i++) {
            double t = (cuts.get(i-1)+cuts.get(i))/2;
            if (!contains(new Point(a.x()+t*dx, a.y()+t*dy))) return false;
        }
        return true;
    }
}
