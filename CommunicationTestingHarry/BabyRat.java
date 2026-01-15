package CommunicationTestingHarry;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;

public class BabyRat extends Robot {
    int[] toCheckWalls;
    int knownMines;

    Direction[] toCenter = {null, null, null, null, null};

    public BabyRat(RobotController rc) throws GameActionException {
        super(rc);
        lastRatKingSeen = rc.getLocation().subtract(rc.getDirection()).subtract(rc.getDirection());
        randomTarget = Util.randomPoint();
        toCheckWalls = new int[20];
        knownMines = 0;
        checkSharedUpdates(true);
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

        if (rc.canTurn(moveDir) && !rc.getDirection().equals(moveDir)) {
            rc.turn(moveDir);
        }

        MovementManager.move(moveDir);
        MicroManager.tryDirtFillup();
    }

    void initTurn() throws GameActionException {
        super.initTurn();

        checkSharedUpdates(false);

        MapLocation ratKing = Util.decodePosition(rc.readSharedArray(2));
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

        for (int i = 0; i < knownMines; i++) {
            rc.setIndicatorDot(new MapLocation((cheeseMines[i] >> 5) * 2, (cheeseMines[i] & 0x1F) * 2), 255, 0, 0);
        }

        // add cheese mines for now, complex prioritization logic later
        rc.squeak(constructSqueak());
    }

    int constructSqueak() throws GameActionException{
        int msg = 0;
        int slots_filled = 0;
        if (TargetManager.towersSeen > 0){
            msg += (4 << 27);

            MapLocation a = TargetManager.cheeseTowers[(TargetManager.towerPointer+7)%8].getMapLocation();
            msg |= (a.x << 18) + (a.y << 12);
            slots_filled++;
        }
        if(TargetManager.towersSeen >= 2){
            msg += (4 << 24);
            MapLocation a = TargetManager.cheeseTowers[(TargetManager.towerPointer+6)%8].getMapLocation();
            msg |= (a.x << 6) + a.y;
            slots_filled++;
            System.out.println(msg);
        }
        /* 
        if (slots_filled < 2 && lastSeenCat != null){
            msg += (3 << (26 - (3 * slots_filled)));
            MapLocation a = lastSeenCat.getLocation();
            msg |= (a.x << (18 - (12*slots_filled))) + (a.y << (12 - (12*slots_filled)));
        }*/

        return msg;
    }

    void endTurn() throws GameActionException {
        if (randomTarget == null || rc.getLocation().distanceSquaredTo(randomTarget) <= 4) {
            randomTarget = Util.randomPoint();
        }

        super.endTurn();
    }

    void checkSharedUpdates(boolean bypass) throws GameActionException {
        // check walls
        int firstDirty = rc.readSharedArray(42);
        int secondDirty = rc.readSharedArray(43);

        if (bypass) {
            firstDirty = 1023;
            secondDirty = 1023;
        }

        int updateCount = 0;

        if (firstDirty > 0 || secondDirty > 0) {
            System.out.println("Dirty Walls");
            for (int i = 0; i < 10; i++) {
                if ((firstDirty & (1 << i)) == 1) {
                    toCheckWalls[updateCount] = i;
                    updateCount++;
                }
                if ((secondDirty & (1 << i)) == 1) {
                    toCheckWalls[updateCount] = 10 + i;
                    updateCount++;
                }
            }
        }

        int nextLocs;
        int idx = 0;
        while (updateCount > 0) {
            nextLocs = rc.readSharedArray(44 + toCheckWalls[updateCount]);
            idx = (lowestIndex + toCheckWalls[updateCount] * 10) % 10 / 10 * 10;
            for (int i = 0; i < 10; i++) {
                if (i >= modBase) {
                    break;
                }
                if ((nextLocs & (1 << i)) == 1) {
                    indirectTiles[indexToY(idx)][indexToX(idx)] = 1;
                }
                idx++;
            }
            updateCount--;
        }

        // check mines (and rat kings technically but we always do that right now)
        int newMine = 0;
        boolean found = false;
        int mineDirty = rc.readSharedArray(1);

        if (bypass) {
            mineDirty = 1023;
        }

        if (mineDirty > 0) {
            for (int i = 0; i < 8; i++) {
                if (((mineDirty & (4 << i)) >> (2 + i)) == 1) {
                    newMine = rc.readSharedArray(4 + i);
                    found = false;
                    for (int j = 0; j < cheeseMines.length; j++) {
                        if (cheeseMines[j] == newMine) {
                            found = true;
                            break;
                        }
                    }
                    if (!found && knownMines < 16) {
                        cheeseMines[knownMines] = newMine;
                        knownMines++;
                    }
                }
            }
        }
    }
}
