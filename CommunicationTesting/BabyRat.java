package CommunicationTesting;

import battlecode.common.*;
import org.apache.commons.collections.MapUtils;

public class BabyRat extends Robot {
    MapLocation lastRatKingSeen;
    MapLocation randomTarget;
    MapInfo[] nearMapInfo;
    int[] toCheckWalls;
    int knownMines;
    MapLocation closestCheese, lastCheeseSeen;

    Direction[] toCenter = {null, null, null, null, null};

    public BabyRat(RobotController rc) throws GameActionException {
        super(rc);
        lastRatKingSeen = rc.getLocation().subtract(rc.getDirection()).subtract(rc.getDirection());
        randomTarget = randomPoint();
        toCheckWalls = new int[20];
        knownMines = 0;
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

        checkSharedUpdates();

        MapLocation ratKing = decodePosition(rc.readSharedArray(2));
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

    void checkSharedUpdates() throws GameActionException {
        // check walls
        int firstDirty = rc.readSharedArray(42);
        int secondDirty = rc.readSharedArray(43);

        int updateCount = 0;

        if (firstDirty > 0 || secondDirty > 0) {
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
        if (mineDirty > 0) {
            for (int i = 0; i < 8; i++) {
                if ((mineDirty & (4 << i)) == 1) {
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
