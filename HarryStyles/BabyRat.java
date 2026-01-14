package HarryStyles;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;

public class BabyRat extends Robot {

    Direction[] toCenter = {null, null, null, null, null};

    public BabyRat(RobotController rc) throws GameActionException {
        super(rc);
        lastRatKingSeen = rc.getLocation().subtract(rc.getDirection()).subtract(rc.getDirection());
        randomTarget = Util.randomPoint();
    }

    void play() throws GameActionException {
        Direction moveDir;
        MapLocation target = TargetManager.getTarget();
        if (target != null) roundTarget = target;

        if (TargetManager.curObjective == TargetManager.Objective.ATTACK_RAT) {
            ThrowMicroManager.tryThrow();
            MicroManager.tryAttackTrap();
        }

        moveDir = Navigation.navigate(roundTarget);
        if (rc.onTheMap(roundTarget)) rc.setIndicatorDot(roundTarget, 0, 255, 255);

        if (TargetManager.curObjective == TargetManager.Objective.ATTACK_RAT) {
            MicroManager.tryAttackTrap();
        }

        if (closestCheese != null && rc.canPickUpCheese(closestCheese)) {
            rc.pickUpCheese(closestCheese);
            lastCheeseSeen = null;
        } else if (rc.getLocation().equals(lastCheeseSeen)) lastCheeseSeen = null;

        if (rc.getRawCheese() > 0 && rc.canTransferCheese(rc.getLocation().add(rc.getDirection()), rc.getRawCheese())) {
            rc.transferCheese(rc.getLocation().add(rc.getDirection()), rc.getRawCheese());
        }

        if (rc.canTurn() && !rc.getDirection().equals(moveDir)) {
            rc.turn(moveDir);
        }

        MovementManager.move(moveDir);
        MicroManager.tryDirtFillup();
    }

    void initTurn() throws GameActionException {
        super.initTurn();

        MapLocation ratKing = Util.decodePosition(rc.readSharedArray(0));
        if (ratKing.distanceSquaredTo(lastRatKingSeen) >= 16 || rc.getLocation().distanceSquaredTo(lastRatKingSeen) <= 16)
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
            randomTarget = Util.randomPoint();
        }

        super.endTurn();
    }
}
