package C418;

import battlecode.common.Direction;
import battlecode.common.MapLocation;

public class Util {
    static int distance(MapLocation A, MapLocation B) {
        return Math.max(Math.abs(A.x - B.x), Math.abs(A.y - B.y));
    }

    static MapLocation addMultipleDir(MapLocation loc, Direction dir, int dd) {
        return new MapLocation(loc.x + dir.dx * dd, loc.y + dir.dy * dd);
    }
}
