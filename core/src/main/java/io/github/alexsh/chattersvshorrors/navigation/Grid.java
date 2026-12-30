package io.github.alexsh.chattersvshorrors.navigation;

import java.awt.geom.Rectangle2D;
import java.util.*;
import java.util.function.IntPredicate;

final class Grid {
    static final int SIZE = 80 * 45;
    final BitSet blocked = new BitSet(SIZE);

    void block(Region region) {
        for (int i = 0; i < SIZE; i++) if (region.blocks(Point.center(i))) blocked.set(i);
    }

    boolean clear(Point a, Point b) {
        for (int i = blocked.nextSetBit(0); i >= 0; i = blocked.nextSetBit(i+1)) {
            Point p = Point.center(i);
            if (new Rectangle2D.Double(p.x()-5,p.y()-5,10,10).intersectsLine(a.x(),a.y(),b.x(),b.y())) return false;
        }
        return true;
    }

    private record Step(int cell, int cost, int estimate) {}

    private static int heuristic(int a, int b) {
        return b < 0 ? 0 : Math.abs(a%80-b%80) + Math.abs(a/80-b/80);
    }

    BitSet reachable(int start) {
        var seen = new BitSet(SIZE);
        search(start, -1, cell -> { seen.set(cell); return false; }, null);
        return seen;
    }

    List<Point> route(Point start, Point goal) {
        if (blocked.get(start.cell()) || blocked.get(goal.cell())) return List.of();
        if (start.cell() == goal.cell()) return List.of(goal);
        var cells = search(start.cell(), goal.cell(), c -> c == goal.cell(), null);
        if (cells.isEmpty()) return List.of();
        var path = new ArrayList<>(cells);
        if (!path.getLast().equals(goal)) path.add(goal);
        return path;
    }

    // For a set of goals use a zero heuristic, so the first reached entrance is nearest.
    List<Point> search(int start, int goal, IntPredicate done, Region limit) {
        if (blocked.get(start) || limit != null && !limit.contains(Point.center(start))) return List.of();
        int[] cost = new int[SIZE], parent = new int[SIZE];
        Arrays.fill(cost, Integer.MAX_VALUE);
        cost[start] = 0;
        parent[start] = -1;
        var open = new PriorityQueue<>(Comparator.comparingInt(Step::estimate).thenComparingInt(Step::cell));
        open.add(new Step(start, 0, 0));
        while (!open.isEmpty()) {
            Step step = open.remove();
            int here = step.cell();
            if (step.cost() != cost[here]) continue;
            if (done.test(here)) {
                var path = new ArrayList<Point>();
                for (int at = here; at != -1; at = parent[at]) path.add(Point.center(at));
                Collections.reverse(path);
                return path;
            }
            for (int to : new int[]{here-80, here-1, here+1, here+80}) {
                if (to < 0 || to >= SIZE || heuristic(here,to) != 1 || blocked.get(to)
                    || cost[to] <= cost[here]+1) continue;
                if (limit != null && !limit.covers(Point.center(here), Point.center(to))) continue;
                cost[to] = cost[here]+1;
                parent[to] = here;
                open.add(new Step(to, cost[to], cost[to]+heuristic(to,goal)));
            }
        }
        return List.of();
    }
}
