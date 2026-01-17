package LadyGaga;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;

public class BabyRat extends Robot {
    int knownMines;
    int initialChecks, bypassLimit;
    int switchDir = 0, tryX = 0;

    Direction[] toCenter = {null, null, null, null, null};

    public BabyRat(RobotController rc) throws GameActionException {
        super(rc);
        lastRatKingSeen = rc.getLocation().subtract(rc.getDirection()).subtract(rc.getDirection());
        randomTarget = Util.randomPoint();
        knownMines = 0;
        initialChecks = 0;
        bypassLimit = Math.ceilDiv(modBase, 200);
        if (rc.getRoundNum() < 20) initialChecks = bypassLimit;
    }

    void play() throws GameActionException {
        System.out.println("Starting slot index: " + currentSlotMapping);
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
            MicroManager.tryBlockCat();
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
        } else if (rc.canTurn() && TargetManager.curObjective != TargetManager.Objective.ATTACK_RAT) {
            if (switchDir % 2 == 0) rc.turn(rc.getDirection().rotateRight());
            else rc.turn(rc.getDirection().rotateLeft());

            switchDir++;
        }
    }

    void initTurn() throws GameActionException {
        super.initTurn();

        if (initialChecks < 5) {
            checkSharedUpdates(true);
            initialChecks++;
        } else {
            checkSharedUpdates(false);
        }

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
        if (rc.getRoundNum() % 2 == 0 && TargetManager.towersSeen > 0){
            msg |= (4 << 27);

            MapLocation a = TargetManager.cheeseTowers[(TargetManager.towerPointer+7)%8].getMapLocation();
            msg |= (a.x << 18) + (a.y << 12);
            slots_filled++;
        }
        if (rc.getRoundNum() % 2 == 0 && TargetManager.towersSeen >= 2){
            msg |= (4 << 24);
            MapLocation a = TargetManager.cheeseTowers[(TargetManager.towerPointer+6)%8].getMapLocation();
            msg |= (a.x << 6) + a.y;
            slots_filled++;
            System.out.println(msg);
        }
        if (rc.getRoundNum() % 2 == 0 && slots_filled < 2 && lastSeenCat != null && catTurn >= rc.getRoundNum() - 3){
            msg += (3 << (27 - (3 * slots_filled)));
            MapLocation a = lastSeenCat.getLocation();
            msg |= (a.x << (18 - (12*slots_filled))) + (a.y << (12 - (12*slots_filled)));
            slots_filled++;
        }

        if (slots_filled == 0){
            int indx = -1;
            int indy = -1;
            boolean assigned = false;
            int reps = 0;

            // randomly select a wall, try 4 times otherwise give up ig
            while(!assigned && reps < 20){
                indx = (tryX = (tryX + 1) % rc.getMapWidth());
                indy = rng.nextInt(0, rc.getMapHeight());

                assigned = (directTiles[indx][indy] != 0);
                reps++;
            }

            if(!assigned) {
                System.out.println("Giving up");
                return msg;
            }

            getLineOriginatingFrom(new MapLocation(indx, indy));
            if (linePoint1 == null || linePoint2 == null) return msg;

            msg |= (0b01 << 30);
            if (directTiles[indx][indy] == 1) msg |= (0b1 << 29);
            msg |= (linePoint1.x << 18) + (linePoint1.y << 12) + (linePoint2.x << 6) + (linePoint2.y);
            // debug prints
            
            System.out.println("Constructing wall squeak from " + linePoint1.x + "," + linePoint1.y + " to " + linePoint2.x + "," + linePoint2.y);
            int p1 = (msg >> 12) & 0xFFF;
            int p2 = (msg) & 0xFFF;
            System.out.println("Squeak encoded as " + msg);
            System.out.println("First point encoded as (" + (p1 >> 6) + "," + (p1 & 0x3F) + ")");
            System.out.println("Second point encoded as (" + (p2 >> 6) + "," + (p2 & 0x3F) + ")"); 
        }

        return msg;
    }

    void endTurn() throws GameActionException {
        if (randomTarget == null || rc.getLocation().distanceSquaredTo(randomTarget) <= 4) {
            randomTarget = Util.randomPoint();
        }

        super.endTurn();

        currentSlotMapping = ((20 * (rc.getRoundNum() - 1)) % modBase);

        // squeaking now attracts cats, so only do it if it's beneficial
        if (myDist(lastRatKingSeen) <= 16 || (Cache.allyCacheSize >= 3 &&
                (lastSeenCat == null || catTurn < rc.getRoundNum() - 3))) {
            // add cheese mines for now, complex prioritization logic later
            rc.squeak(constructSqueak());
        }

        if (lastSeenCat != null && catTurn >= rc.getRoundNum() - 3)
            rc.setIndicatorDot(lastSeenCat.location, 255, 128, 128);

        // debug dots
        int row = (rc.getRoundNum() % rc.getMapHeight()) / 2;
        for (int i = 0; i < rc.getMapWidth() / 2; ++i) {
            if (indirectTiles[i][row] <= -1) {
                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 255, 0, 0);
            } else if (indirectTiles[i][row] == 0) {
                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 0, 255, 0);
            } else if (indirectTiles[i][row] >= 1) {
                rc.setIndicatorDot(new MapLocation(i * 2, row * 2), 0, 0, 255);
            }
        }
    }

    static int[] toCheckWalls = new int[20];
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
            if (!bypass) {
                System.out.println("Dirty Walls");
            } else {
                System.out.println("Bypassing");
            }

            for (int i = 0; i < 10; i++) {
                if ((firstDirty & (1 << i)) != 0) {
                    toCheckWalls[updateCount] = 9-i;
                    updateCount++;
                }
                if ((secondDirty & (1 << i)) != 0) {
                    toCheckWalls[updateCount] = 10 + 9-i;
                    updateCount++;
                }
            }

            if (updateCount == 0) {
                System.out.println("Despair");
            }
        }

        int nextLocs;
        int idx = 0;
        while (updateCount > 0) {
            nextLocs = rc.readSharedArray(44 + toCheckWalls[updateCount - 1]);
            idx = ((currentSlotMapping + toCheckWalls[updateCount - 1] * 10) % modBase);
            for (int i = 0; i < 10 && idx + i < totalNumSlots; i++) {
                int x = indexToX(idx + i), y = indexToY(idx + i);
                if (selfKnownIndirect[x][y]) continue;

                int val = (nextLocs & (1 << i)) != 0 ? -1 : 1;
                indirectTiles[indexToX(idx + i)][indexToY(idx + i)] = val;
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
