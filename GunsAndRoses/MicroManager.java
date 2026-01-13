package GunsAndRoses;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;

public class MicroManager {
    static void tryAttackTrap() throws GameActionException {
        if (Robot.nearEnemies.length == 0
                || (Robot.rc.getRawCheese() < 30 && Robot.rc.getGlobalCheese() < 500)
                || Robot.rc.getRoundNum() - Robot.placeTrapTurn <= 1)
            return;

        for (int i = Robot.nearEnemies.length-1; i>=0; i--) {
            RobotInfo info = Robot.nearEnemies[i];

            Direction dir = Robot.rc.getLocation().directionTo(info.location);
            for (int j=7; j>=0; j--) {
                if (Robot.rc.canPlaceRatTrap(info.location.add(dir))) {
                    Robot.rc.placeRatTrap(info.location.add(dir));
                    Robot.placeTrapTurn = Robot.rc.getRoundNum();
                    return;
                }

                dir = dir.rotateRight();
            }
        }
    }

    static void tryBlockCat() throws GameActionException {
        if (Robot.closestCat != null
                && Robot.rc.getLocation().distanceSquaredTo(Robot.closestCat.location) <= 25
                && Robot.rc.getRoundNum() - Robot.placeTrapTurn > 2) {
            Direction dir = Robot.closestCat.getLocation().directionTo(Robot.rc.getLocation());
            boolean placed = false;
            for (int i=7; i>=0; i--) {
                MapLocation target;
                switch (dir) {
                    case NORTH, EAST, NORTHEAST -> {
                        target = Robot.closestCat.location.add(dir).add(dir);
                    }
                    default -> {
                        target = Robot.closestCat.location.add(dir);
                    }
                }

                if (Robot.rc.canPlaceCatTrap(target)) {
                    Robot.rc.placeCatTrap(target);
                    placed = true;
                } else if (Robot.rc.canPlaceDirt(target)) {
                    Robot.rc.placeDirt(target);
                    placed = true;
                }

                if (placed) {
                    Robot.placeTrapTurn = Robot.rc.getRoundNum();
                    break;
                }

                dir = dir.rotateRight();
            }
        }
    }

    static void tryDirtFillup() throws GameActionException {
        if (Robot.rc.getDirt() > 5 || !Robot.rc.isActionReady()) return;

        Direction dir = Robot.rc.getDirection();
        MapLocation loc = Robot.rc.getLocation();
        if (Robot.rc.canRemoveDirt(loc.add(dir))) {
            Robot.rc.removeDirt(loc.add(dir));
        } else if (Robot.rc.canRemoveDirt(loc.add(dir.rotateRight()))) {
            Robot.rc.removeDirt(loc.add(dir.rotateRight()));
        } else if (Robot.rc.canRemoveDirt(loc.add(dir.rotateLeft()))) {
            Robot.rc.removeDirt(loc.add(dir.rotateLeft()));
        }
    }
}
