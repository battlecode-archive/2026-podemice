package CommunicationTestingHarry;

import battlecode.common.Direction;
import battlecode.common.MapLocation;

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
}
