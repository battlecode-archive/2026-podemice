package SqueakTesting;

import battlecode.common.*;

public class BabyRat extends Robot {
    MapLocation lastRatKingSeen;
    MapLocation center;
    MapInfo[] nearMapInfo;
    MapLocation closestCheese;

    Direction[] toCenter = {null, null, null, null, null};

    public BabyRat(RobotController rc) throws GameActionException {
        super(rc);
        Navigation.initNav(rc);
        lastRatKingSeen = rc.getLocation().subtract(rc.getDirection()).subtract(rc.getDirection());
        center = new MapLocation(rc.getMapWidth() / 2, rc.getMapHeight() / 2);
    }

    void play() throws GameActionException {
        Direction moveDir;
        MapLocation roundTarget;
        if (rc.getRawCheese() > 10) {
            roundTarget = lastRatKingSeen;
        } else if (closestCheese != null) {
            roundTarget = closestCheese;
        } else {
            roundTarget = rc.getLocation().add(rc.getDirection());
        }

        moveDir = Navigation.navigate(roundTarget);
        if (rc.onTheMap(roundTarget)) rc.setIndicatorDot(roundTarget, 255, 255, 255);
        rc.setIndicatorString("" + moveDir);

        if (closestCheese != null && rc.canPickUpCheese(closestCheese)) {
            rc.pickUpCheese(closestCheese);
        }

        if (rc.getRawCheese() > 0 && rc.canTransferCheese(rc.getLocation().add(rc.getDirection()), rc.getRawCheese())) {
            rc.transferCheese(rc.getLocation().add(rc.getDirection()), rc.getRawCheese());
        }

        if (rc.canTurn() && !rc.getDirection().equals(moveDir)) {
            rc.turn(moveDir);
        }

        if (rc.canMove(moveDir)) {
            rc.move(moveDir);
        }

        if (rc.canTurn() && rng.nextInt(0, 4) == 0) {
            rc.turn(toCenter[rng.nextInt(0, 5)]);
        }
    }

    void initTurn() throws GameActionException {
        toCenter[2] = rc.getLocation().directionTo(center);
        toCenter[0] = toCenter[2].rotateLeft().rotateLeft();
        toCenter[1] = toCenter[2].rotateLeft();
        toCenter[3] = toCenter[2].rotateRight();
        toCenter[4] = toCenter[2].rotateRight().rotateRight();

        nearMapInfo = rc.senseNearbyMapInfos();
        closestCheese = null;

        for (int i=nearMapInfo.length-1; i>=0; i--) {
            if (nearMapInfo[i].getCheeseAmount() > 0) {
                if (closestCheese == null ||
                        myDist(closestCheese) > myDist(nearMapInfo[i].getMapLocation())) {
                    closestCheese = nearMapInfo[i].getMapLocation();
                }
            }
        }
    }

    int myDist(MapLocation loc) {
        return rc.getLocation().distanceSquaredTo(loc);
    }
}
