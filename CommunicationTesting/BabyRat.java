package CommunicationTesting;

import battlecode.common.*;
import org.apache.commons.collections.MapUtils;

public class BabyRat extends Robot {
    MapLocation lastRatKingSeen;
    MapLocation randomTarget;
    MapInfo[] nearMapInfo;
    MapLocation closestCheese, lastCheeseSeen;

    Direction[] toCenter = {null, null, null, null, null};

    public BabyRat(RobotController rc) throws GameActionException {
        super(rc);
        lastRatKingSeen = rc.getLocation().subtract(rc.getDirection()).subtract(rc.getDirection());
        randomTarget = randomPoint();
    }

    MapLocation randomPoint() {
        return new MapLocation(rng.nextInt(0, rc.getMapWidth()), rng.nextInt(0, rc.getMapHeight()));
    }

    void play() throws GameActionException {
        Direction moveDir;
        MapLocation roundTarget;
        if (rc.getRawCheese() > (rc.getMapWidth() + rc.getMapHeight()) / 4) {
            roundTarget = lastRatKingSeen;
        } else if (lastCheeseSeen != null) {
            roundTarget = lastCheeseSeen;
        } else {
            roundTarget = randomTarget;
        }

        moveDir = Navigation.navigate(roundTarget);
        if (rc.onTheMap(roundTarget)) rc.setIndicatorDot(roundTarget, 255, 255, 255);

        if (closestCheese != null && rc.canPickUpCheese(closestCheese)) {
            rc.pickUpCheese(closestCheese);
            lastCheeseSeen = null;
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
    }

    void initTurn() throws GameActionException {
        super.initTurn();

        MapLocation ratKing = decodePosition(rc.readSharedArray(0));
        if (ratKing.distanceSquaredTo(lastRatKingSeen) >= 16)
            lastRatKingSeen = ratKing;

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

        if (closestCheese != null &&
                (lastCheeseSeen == null || myDist(lastCheeseSeen) > myDist(closestCheese))) {
            lastCheeseSeen = closestCheese;
        }
    }

    void endTurn() throws GameActionException {
        if (randomTarget == null || rc.getLocation().distanceSquaredTo(randomTarget) <= 4) {
            randomTarget = randomPoint();
        }
    }
}
