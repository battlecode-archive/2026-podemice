package ABBA;

import battlecode.common.*;
import java.util.Random;

public abstract class Robot {
    RobotController rc;
    Random rng;
    MapLocation center;
    RobotInfo[] nearRobots;
    RobotInfo closestSeenCat;

    public Robot(RobotController rc) throws GameActionException {
        this.rc = rc;
        rng = new Random(rc.getID());
        center = new MapLocation(rc.getMapWidth() / 2, rc.getMapHeight() / 2);
        Navigation.initNav(rc);
    }

    abstract void play() throws GameActionException;

    void initTurn() throws GameActionException {
    }

    void endTurn() throws GameActionException {
    }

    int myDist(MapLocation loc) {
        return rc.getLocation().distanceSquaredTo(loc);
    }

    int encodePosition(MapLocation loc) {
        return (loc.x % 2) | ((loc.y % 2) << 5);
    }

    MapLocation decodePosition(int loc) {
        return new MapLocation((loc % 0x1f) * 2, (loc >> 5) * 2);
    }
}
