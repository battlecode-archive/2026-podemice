package ZaraLarssonCOPY;

import battlecode.common.Direction;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;

public class Util {
    static int distance(MapLocation A, MapLocation B) {
        return Math.max(Math.abs(A.x - B.x), Math.abs(A.y - B.y));
    }

    static MapLocation addMultipleDir(MapLocation loc, Direction dir, int dd) {
        return new MapLocation(loc.x + dir.dx * dd, loc.y + dir.dy * dd);
    }

    static int encodePosition(MapLocation loc) {
        return (loc.x / 2) | ((loc.y / 2) << 5);
    }

    static MapLocation decodePosition(int loc) {
        return new MapLocation((loc & 0x1f) * 2, (loc >> 5) * 2);
    }

    static MapLocation randomPoint() {
        return new MapLocation(Robot.rng.nextInt(0, Robot.rc.getMapWidth()), Robot.rng.nextInt(0, Robot.rc.getMapHeight()));
    }

    static boolean adjacentToCat(MapLocation loc, MapLocation cat) {
        if (loc.x >= cat.x+2) loc = loc.add(Direction.WEST);
        if (loc.y >= cat.y+2) loc = loc.add(Direction.SOUTH);
        return loc.isAdjacentTo(cat);
    }

    static boolean ratCanAttack(RobotInfo rat, MapLocation loc) {
        MapLocation rLoc = rat.location;
        if (rLoc.distanceSquaredTo(loc) > 2) return false;

        return rLoc.add(rat.direction).equals(loc)
                || rLoc.add(rat.direction.rotateLeft()).equals(loc)
                || rLoc.add(rat.direction.rotateRight()).equals(loc);
    }

    static boolean ratCanAttack(MapLocation rLoc, Direction rDir, MapLocation loc) {
        if (rLoc.distanceSquaredTo(loc) > 2) return false;

        return rLoc.add(rDir).equals(loc)
                || rLoc.add(rDir.rotateLeft()).equals(loc)
                || rLoc.add(rDir.rotateRight()).equals(loc);
    }

    static boolean canCatSee(RobotInfo cat, MapLocation loc) {
        double x1 = cat.direction.dx, y1 = cat.direction.dy;
        double x2 = loc.x - cat.location.x - 0.5, y2 = loc.y - cat.location.y - 0.5;

        return x1 * x2 + y1 * y2 >= 0 && x2 * x2 + y2 * y2 < 18;
    }

    static MapLocation nBehindCat(RobotInfo cat, int n) {
        int x = cat.location.x - cat.direction.dx * n + (cat.direction.dx == -1 ? 1 : 0);
        int y = cat.location.y - cat.direction.dy * n + (cat.direction.dy == -1 ? 1 : 0);
        return new MapLocation(x, y);
    }

    // can probably use .ordinal() but eh
    static int dirToInt(Direction dir) {
        switch (dir) {
            case NORTH:     return 0;
            case NORTHEAST: return 1;
            case EAST:      return 2;
            case SOUTHEAST: return 3;
            case SOUTH:     return 4;
            case SOUTHWEST: return 5;
            case WEST:      return 6;
            case NORTHWEST: return 7;
            case CENTER:    return 8;
        }

        return -1;
    }

    static Direction intToDir(int id) {
        return Constants.allDirections[id];
    }
}
