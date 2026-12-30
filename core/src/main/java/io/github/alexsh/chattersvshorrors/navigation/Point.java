package io.github.alexsh.chattersvshorrors.navigation;

public record Point(double x, double y) {
    public Point {
        if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Invalid coordinates");
    }

    public double distance(Point p) {
        return Math.hypot(p.x - x, p.y - y);
    }

    public Point towards(Point p, double distance) {
        double length = distance(p);
        if (length <= distance) return p;
        return new Point(x + (p.x - x) * distance / length, y + (p.y - y) * distance / length);
    }

    int cell() {
        if (x < 0 || x >= 800 || y <= 0 || y > 450) throw new IllegalArgumentException("Outside map " + this);
        return (int) ((450 - y) / 10) * 80 + (int) (x / 10);
    }

    static Point center(int cell) {
        return new Point(cell % 80 * 10 + 5, 445 - cell / 80 * 10);
    }
}
