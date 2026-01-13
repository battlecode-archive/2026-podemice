package FrankSinatra;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.RobotController;

public class RatKing extends Robot {
    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
    }

    void play() throws GameActionException {
        if (rc.getCurrentRatCost() < 30 && rc.canBuildRat(rc.getLocation().add(rc.getDirection()).add(rc.getDirection()))) {
            rc.buildRat(rc.getLocation().add(rc.getDirection()).add(rc.getDirection()));
        }

        Direction away = (lastSeenCat == null || (rc.getRoundNum() - catTurn > 3) ? center : lastSeenCat.location).directionTo(rc.getLocation());
        Direction moveDir = Navigation.navigate(Util.addMultipleDir(rc.getLocation(), away, 10));
        MovementManager.move(moveDir);

        MicroManager.tryBlockCat();
    }

    void initTurn() throws GameActionException {
        super.initTurn();
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(0, Util.encodePosition(rc.getLocation()));
    }
}
