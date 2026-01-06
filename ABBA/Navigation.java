package ABBA;

import battlecode.common.*;
public class Navigation {
    static RobotController rc;
    static MapLocation lastTarget = null, lastPosition = null;
    static Direction lastDir = null;
    static boolean rotRight = true;

    static void initNav(RobotController rc) {
        Navigation.rc = rc;
    }

    static Direction navigate(MapLocation target) throws GameActionException {
        if (!rc.isMovementReady())
            return Direction.CENTER;

        if (target != lastTarget) {
            // reset nav
            lastTarget = target;
            lastPosition = null;
        }

        if (rc.getLocation() != lastPosition) {
            lastDir = rc.getLocation().directionTo(target);
            lastPosition = rc.getLocation();
        }

        Direction desiredDir = Direction.CENTER;
        int bestScore = Integer.MAX_VALUE;
        for (int i=7; i>=0; i--) {
            Direction dir = RobotPlayer.directions[i];
            MapLocation dest = rc.getLocation().add(dir);
            int score = lastTarget.distanceSquaredTo(dest) * 3 +
                    (rc.canSenseLocation(dest) ? (rc.canMove(dir) ? -30 : 30) : 0);

            if (score < bestScore) {
                desiredDir = dir;
                bestScore = score;
            }
        }

        lastDir = desiredDir;
        return desiredDir;
    }

    static MapLocation addMultipleDir(MapLocation loc, Direction dir, int dd) {
        return new MapLocation(loc.x + dir.dx * dd, loc.y + dir.dy * dd);
    }
}
