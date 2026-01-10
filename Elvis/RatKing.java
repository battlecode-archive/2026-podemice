package Elvis;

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

        if (closestCat != null && rc.getLocation().distanceSquaredTo(closestCat.location) <= 25
                && rc.isCooperation() && rc.getRoundNum() - placeTrapTurn > 2) {
            Direction dir = closestCat.getLocation().directionTo(rc.getLocation());
            boolean placed = false;
            for (int i=7; i>=0; i--) {
                switch (dir) {
                    case NORTH, EAST, NORTHEAST -> {
                        if (rc.canPlaceCatTrap(closestCat.location.add(dir).add(dir))) {
                            rc.placeCatTrap(closestCat.location.add(dir).add(dir));
                            placed = true;
                        }
                    }
                    default -> {
                        if (rc.canPlaceCatTrap(closestCat.location.add(dir))) {
                            rc.placeCatTrap(closestCat.location.add(dir));
                            placed = true;
                        }
                    }
                }

                if (placed) {
                    placeTrapTurn = rc.getRoundNum();
                    break;
                }

                dir = dir.rotateRight();
            }
        }
    }

    void initTurn() throws GameActionException {
        super.initTurn();
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(0, Util.encodePosition(rc.getLocation()));
    }
}
