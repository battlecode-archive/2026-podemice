package KatyPerry;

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
        } else if (TargetManager.curObjective == TargetManager.Objective.DANGER) {
            MicroManager.tryAttackCat();
        }

        moveDir = Navigation.navigate(roundTarget);
        if (rc.onTheMap(roundTarget)) rc.setIndicatorDot(roundTarget, 0, 255, 255);

        if (TargetManager.curObjective == TargetManager.Objective.ATTACK_RAT) {
            MicroManager.tryAttackTrap();
        } else if (TargetManager.curObjective == TargetManager.Objective.DANGER) {
            MicroManager.tryAttackCat();
        }

        if (closestCheese != null && rc.canPickUpCheese(closestCheese)) {
            rc.pickUpCheese(closestCheese);
            lastCheeseSeen = null;
        } else if (rc.getLocation().equals(lastCheeseSeen)) lastCheeseSeen = null;

        if (rc.getRawCheese() > 0 && rc.canTransferCheese(rc.getLocation().add(rc.getDirection()), rc.getRawCheese())) {
            rc.transferCheese(rc.getLocation().add(rc.getDirection()), rc.getRawCheese());
        }

        MovementManager.move(moveDir);
        MicroManager.tryDirtFillup();

        if (TargetManager.curObjective == TargetManager.Objective.DANGER) {
            if (rc.canTurn()) rc.turn(rc.getLocation().directionTo(lastSeenCat.location));
        }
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
    }

    int constructSqueak() throws GameActionException{
        int msg = 0;
        int slots_filled = 0;
        if (TargetManager.towersSeen > 0){
            msg |= (4 << 27);

            MapLocation a = TargetManager.cheeseTowers[(TargetManager.towerPointer-1)%8].getMapLocation();
            msg |= (a.x << 18) + (a.y << 12);
            slots_filled++;
        }
        if(TargetManager.towersSeen >= 2){
            msg |= (4 << 24);
            MapLocation a = TargetManager.cheeseTowers[(TargetManager.towerPointer-2)%8].getMapLocation();
            msg |= (a.x << 6) + a.y;
            slots_filled++;
            System.out.println(msg);
        }
        if (slots_filled < 2 && lastSeenCat != null){
            msg += (3 << (27 - (3 * slots_filled)));
            MapLocation a = lastSeenCat.getLocation();
            msg |= (a.x << (18 - (12*slots_filled))) + (a.y << (12 - (12*slots_filled)));
        }
        if (slots_filled == 0){
            int indx = -1;
            int indy = -1;
            boolean assigned = false;
            int reps = 0;

            // randomly select a wall, try 4 times otherwise give up ig
            while(!assigned && reps < 4){
                indx = (int) Math.floor(Math.random() * directTiles.length);
                indy = (int) Math.floor(Math.random() * directTiles[0].length);

                assigned = (directTiles[indx][indy] < 0);
                reps++;
            }
            if(!assigned) return msg;

            getLineOriginatingFrom(new MapLocation(indx, indy));
            if(linePoint1 == null || linePoint2 == null) return msg;

            msg |= (0b01 << 30);
            msg |= (linePoint1.x << 18) + (linePoint1.y << 12) + (linePoint2.x << 6) + (linePoint2.y);
        }

        return msg;
    }

    void endTurn() throws GameActionException {
        if (randomTarget == null || rc.getLocation().distanceSquaredTo(randomTarget) <= 4) {
            randomTarget = Util.randomPoint();
        }

        super.endTurn();

        // squeaking now attracts cats, so only do it if it's beneficial
        if (myDist(lastRatKingSeen) <= 16 || Cache.allyCacheSize >= 3) {
            // add cheese mines for now, complex prioritization logic later
            rc.squeak(constructSqueak());
        }

        if (Robot.lastSeenCat != null && Robot.catTurn >= rc.getRoundNum() - 3)
            rc.setIndicatorDot(lastSeenCat.location, 255, 128, 128);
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
