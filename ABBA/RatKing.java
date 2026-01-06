package ABBA;

import battlecode.common.*;

public class RatKing extends Robot {
    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
    }

    void play() throws GameActionException {
        if (rc.canTurn()) {
            rc.turn(RobotPlayer.directions[rng.nextInt(0, 8)]);
        }

        if (rc.getCurrentRatCost() < 40 && rc.canBuildRobot(rc.getLocation().add(rc.getDirection()).add(rc.getDirection()))) {
            rc.buildRobot(rc.getLocation().add(rc.getDirection()).add(rc.getDirection()));
        }

        Direction away = (closestSeenCat == null ? center : closestSeenCat.location).directionTo(rc.getLocation());
        Direction moveDir = Navigation.navigate(Navigation.addMultipleDir(rc.getLocation(), away, 10));
        if (rc.canMove(moveDir))
            rc.move(moveDir);
    }

    void initTurn() {
        nearRobots = rc.senseNearbyRobots();
        closestSeenCat = null;

        for (int i=nearRobots.length-1; i>=0; i--) {
            if (nearRobots[i].type == UnitType.CAT) {
                if (closestSeenCat == null || myDist(nearRobots[i].location) < myDist(closestSeenCat.location)) {
                    closestSeenCat = nearRobots[i];
                }
            }
        }
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(0, encodePosition(rc.getLocation()));
    }
}
