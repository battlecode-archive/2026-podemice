package SqueakTesting;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;
public class Navigation {
    static RobotController rc;
    static MapLocation lastTarget = null, lastPosition = null;
    static Direction lastDir = null;
    static void initNav(RobotController rc) {
        Navigation.rc = rc;
    }

    static Direction navigate(MapLocation target) throws GameActionException {
        if (target != lastTarget) {
            // reset nav
            lastTarget = target;
            lastPosition = null;
        }

        if (rc.getLocation() != lastPosition) {
            lastDir = rc.getLocation().directionTo(target);
            lastPosition = rc.getLocation();
        }

        Direction desiredDir = lastDir;
        while (rc.canSenseLocation(rc.getLocation().add(desiredDir)) &&
                (!rc.sensePassability(rc.getLocation().add(desiredDir)) ||
                    rc.canSenseRobotAtLocation(rc.getLocation().add(desiredDir)))) {
            desiredDir = desiredDir.rotateRight();
        }

        lastDir = desiredDir;
        return desiredDir;
    }
}
