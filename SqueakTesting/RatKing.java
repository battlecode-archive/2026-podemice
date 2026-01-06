package SqueakTesting;

import battlecode.common.GameActionException;
import battlecode.common.RobotController;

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
    }
}
