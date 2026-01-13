package Beatles;

import battlecode.common.Direction;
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

        if (rc.getCurrentRatCost() < 30 && rc.canBuildRat(rc.getLocation().add(rc.getDirection()).add(rc.getDirection()))) {
            rc.buildRat(rc.getLocation().add(rc.getDirection()).add(rc.getDirection()));
        }

        Direction away = (lastSeenCat == null || (rc.getRoundNum() - catTurn > 3) ? center : lastSeenCat.location).directionTo(rc.getLocation());
        Direction moveDir = Navigation.navigate(Navigation.addMultipleDir(rc.getLocation(), away, 10));
        if (rc.canMove(moveDir))
            rc.move(moveDir);
    }

    void initTurn() throws GameActionException {
        super.initTurn();
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(0, encodePosition(rc.getLocation()));
    }
}
