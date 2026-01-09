package CommunicationTesting;

import battlecode.common.*;

public class Squeaker extends Robot {
    MapLocation lastRatKingSeen;
    MapLocation center;
    MapInfo[] nearMapInfo;
    MapLocation closestCheese;
    MapLocation target;

    Direction[] toCenter = {null, null, null, null, null};
    int turnsAlive;

    public Squeaker(RobotController rc) throws GameActionException {
        super(rc);
        Navigation.initNav(rc, this);
        lastRatKingSeen = rc.getLocation().subtract(rc.getDirection()).subtract(rc.getDirection());
        center = new MapLocation(rc.getMapWidth() / 2, rc.getMapHeight() / 2);
        turnsAlive = 0;

        switch (rng.nextInt(0, 3)) {
            case 0:
                target = new MapLocation(rc.getMapWidth() - lastRatKingSeen.x, rc.getMapHeight() - lastRatKingSeen.y);
                break;
            case 1:
                target = new MapLocation(rc.getMapWidth() - lastRatKingSeen.x, lastRatKingSeen.y);
                break;
            case 2:
                target = new MapLocation(lastRatKingSeen.x, rc.getMapHeight() - lastRatKingSeen.y);
                break;
        }

        System.out.println("raaaaah");
    }

    void play() throws GameActionException {
        Direction moveDir;
        moveDir = Navigation.navigate(target);

        if (rc.canTurn() && !rc.getDirection().equals(moveDir)) {
            rc.turn(moveDir);
        }

        if (rc.canMove(moveDir) &&
                (rc.getHealth() < 100 || rng.nextInt() > 0)) {
            rc.move(moveDir);
        }

        if (turnsAlive > 10) { // bait cats
            rc.squeak(0);
        }
    }

    void initTurn() throws GameActionException {
        toCenter[2] = rc.getLocation().directionTo(center);
        toCenter[0] = toCenter[2].rotateLeft().rotateLeft();
        toCenter[1] = toCenter[2].rotateLeft();
        toCenter[3] = toCenter[2].rotateRight();
        toCenter[4] = toCenter[2].rotateRight().rotateRight();

        turnsAlive++;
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

    void endTurn() {

    }

    int myDist(MapLocation loc) {
        return rc.getLocation().distanceSquaredTo(loc);
    }
}
