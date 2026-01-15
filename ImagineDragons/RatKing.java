package ImagineDragons;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.RobotController;

public class RatKing extends Robot {
    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
    }

    void play() throws GameActionException {
        if (rc.getCurrentRatCost() < 40) {
            Direction dir = rc.getDirection();
            for (int i=7; i>=0; i--) {
                if (rc.canBuildRat(rc.getLocation().add(dir).add(dir))) {
                    rc.buildRat(rc.getLocation().add(dir).add(dir));
                    break;
                }

                dir = dir.rotateRight();
            }
        }

        Direction away = ((lastSeenCat == null || rc.getRoundNum() - catTurn > 3) ? center : lastSeenCat.location).directionTo(rc.getLocation());
        Direction moveDir = Navigation.navigate(Util.addMultipleDir(rc.getLocation(), away, 10));

        if (rc.onTheMap(Util.addMultipleDir(rc.getLocation(), away, 10)))
            rc.setIndicatorDot(Util.addMultipleDir(rc.getLocation(), away, 10), 0, 255, 255);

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
