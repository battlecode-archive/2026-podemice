package ZaraLarsson;

import battlecode.common.*;

public class BabyRat extends Robot {
    int knownMines;
    int initialChecks, bypassLimit;
    int switchDir = 0;

    Direction[] toCenter = {null, null, null, null, null};

    public BabyRat(RobotController rc) throws GameActionException {
        super(rc);
        lastRatKingSeen = rc.getLocation().subtract(rc.getDirection()).subtract(rc.getDirection());
        randomTarget = Util.randomPoint();
        knownMines = 0;
        initialChecks = 0;
        bypassLimit = Math.ceilDiv(Comms.modBase, 200);
        if (rc.getRoundNum() < 20) initialChecks = bypassLimit;
    }

    void play() throws GameActionException {
//        System.out.println("Starting slot index: " + currentSlotMapping);
        Direction moveDir = null;
        MapLocation target = TargetManager.getTarget();
        if (target != null) roundTarget = target;

//        Debug.appendWord("Selected target. ");

        if (TargetManager.curObjective == TargetManager.Objective.ATTACK_RAT || rc.getCarrying() != null) {
            if (TargetManager.curObjective == TargetManager.Objective.ATTACK_RAT)
                MicroManager.microRatMovement();

            ThrowMicroManager.tryPickup();
            ThrowMicroManager.tryThrow();
            MicroManager.tryAttackTrap();
        } else if (TargetManager.curObjective == TargetManager.Objective.DANGER) {
            MicroManager.tryAttackCat();
        }

//        Debug.appendWord("Micro 1. ");

        if (TargetManager.curObjective != TargetManager.Objective.ATTACK_RAT)
            moveDir = Navigation.navigate(roundTarget);

        if (rc.onTheMap(roundTarget)) rc.setIndicatorDot(roundTarget, 0, 255, 255);

//        Debug.appendWord("Nav. ");

        if (TargetManager.curObjective == TargetManager.Objective.ATTACK_RAT) {
            MicroManager.microRatMovement();

            ThrowMicroManager.tryPickup();
            MicroManager.tryAttackTrap();
        } else if (TargetManager.curObjective == TargetManager.Objective.DANGER) {
            MicroManager.tryAttackCat();
            if (rc.getHealth() >= 1000 || rc.getRawCheese() >= 10) MicroManager.tryBlockCat(false);
        }

//        Debug.appendWord("Micro 2. ");

        if (TargetManager.curObjective != TargetManager.Objective.ATTACK_RAT && rc.getRawCheese() <= 100) {
            if (closestCheese != null && rc.canPickUpCheese(closestCheese())) {
                for (int i=7; i>=0; i--)
                    if (rc.canPickUpCheese(rc.getLocation().add(Constants.directions[i])))
                        rc.pickUpCheese(rc.getLocation().add(Constants.directions[i]));

                lastCheeseSeen = null;
                closestCheeseDist = Constants.INF;
            }
        } else if (rc.getLocation().equals(lastCheeseSeen)) {
            lastCheeseSeen = null;
            closestCheeseDist = Constants.INF;
        }

        if (rc.getRawCheese() > 0 && lastRatKingSeen != null && myDist(lastRatKingSeen) <= 20) {
            tryTransferCheese(lastRatKingSeen);
        }

        if (TargetManager.curObjective != TargetManager.Objective.ATTACK_RAT) {
            MovementManager.move(moveDir);
            MicroManager.tryDirtFillup();
        }

        if (TargetManager.curObjective == TargetManager.Objective.DANGER) {
            if (rc.canTurn()) rc.turn(rc.getLocation().directionTo(closeCat.location));
        } else if (rc.canTurn() && TargetManager.curObjective == TargetManager.Objective.RETREAT) {
            MapLocation closest = Cache.closestEnemy().location;
            if (closest != null) rc.turn(rc.getLocation().directionTo(closest));
        } else if (rc.canTurn() && TargetManager.curObjective != TargetManager.Objective.ATTACK_RAT) {
            if (switchDir % 2 == 0) rc.turn(rc.getDirection().rotateRight());
            else rc.turn(rc.getDirection().rotateLeft());

            switchDir++;
        } else if (rc.canTurn()) {
            RobotInfo ri = Cache.closestEnemy();
            if (ri != null) {
                Direction dir = rc.getLocation().directionTo(ri.location);
                if (!rc.getDirection().equals(dir) && dir != Direction.CENTER)
                    rc.turn(dir);
            }
        }

//        Debug.appendWord("Ended play. ");
    }

    void initTurn() throws GameActionException {
        super.initTurn();

        Comms.checkSharedUpdates(false);

        MapLocation ratKing = null;
        for (int i=13; i<18; i++) {
            int val = rc.readSharedArray(i);
            if (val != 0x3FF) {
                MapLocation loc = Util.decodePosition(val);
                if (ratKing == null || myDist(loc) < myDist(ratKing))
                    ratKing = loc;
            }
        }
        if (ratKing.distanceSquaredTo(lastRatKingSeen) >= 16 || rc.getLocation().distanceSquaredTo(lastRatKingSeen) <= 25)
            lastRatKingSeen = ratKing;

        toCenter[2] = rc.getLocation().directionTo(center);
        toCenter[0] = toCenter[2].rotateLeft().rotateLeft();
        toCenter[1] = toCenter[2].rotateLeft();
        toCenter[3] = toCenter[2].rotateRight();
        toCenter[4] = toCenter[2].rotateRight().rotateRight();

        nearMapInfo = rc.senseNearbyMapInfos();
        closestCheese = closestCheese();

        if (closestCheese != null &&
                (lastCheeseSeen == null || closestCheeseDist > myDist(closestCheese))) {
            lastCheeseSeen = closestCheese;
            closestCheeseDist = myDist(closestCheese);
        }
    }

    MapLocation closestCheese() {
        MapLocation closestCheese = null;

        for (int i=nearMapInfo.length-1; i>=0; i--) {
            if (nearMapInfo[i].getCheeseAmount() > 0) {
                if (closestCheese == null ||
                        myDist(closestCheese) > myDist(nearMapInfo[i].getMapLocation())) {
                    closestCheese = nearMapInfo[i].getMapLocation();
                    closestCheeseDist = myDist(nearMapInfo[i].getMapLocation());
                }
            }
        }

        return closestCheese;
    }

    void endTurn() throws GameActionException {
        Debug.appendWord(Cache.enemyCacheSize + " " + Cache.allyCacheSize);

        super.endTurn();

        if (myDist(lastRatKingSeen) <= 16 || Cache.allyCacheSize >= 1) {
            // add cheese mines for now, complex prioritization logic later
            rc.squeak(Comms.constructSqueak());
        }

//        Cache.displayCache();
        Comms.readSqueaks();

        Comms.endTurn();

        if (TargetManager.curObjective == TargetManager.Objective.BUILD_RAT_KING
                && rc.canBecomeRatKing() && myDist(roundTarget) <= 4) {
            rc.becomeRatKing();
            RobotPlayer.r = new RatKing(rc);
        }
    }

    static void tryTransferCheese(MapLocation king) throws GameActionException {
        Direction dir = king.directionTo(rc.getLocation());
        if (rc.canTransferCheese(king.add(dir), rc.getRawCheese()))
            rc.transferCheese(king.add(dir), rc.getRawCheese());
        else if (rc.canTransferCheese(king.add(dir.rotateRight()), rc.getRawCheese()))
            rc.transferCheese(king.add(dir.rotateRight()), rc.getRawCheese());
        else if (rc.canTransferCheese(king.add(dir.rotateLeft()), rc.getRawCheese()))
            rc.transferCheese(king.add(dir.rotateLeft()), rc.getRawCheese());
    }
}
