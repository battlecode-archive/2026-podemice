package FrankSinatra;

import battlecode.common.*;

import java.util.Random;

public abstract class Robot {
    static RobotController rc;
    static final Direction[] directions = {
            Direction.NORTH,
            Direction.NORTHEAST,
            Direction.EAST,
            Direction.SOUTHEAST,
            Direction.SOUTH,
            Direction.SOUTHWEST,
            Direction.WEST,
            Direction.NORTHWEST,
    };

    static Random rng;
    static MapLocation center;

    static MapLocation roundTarget;
    static RobotInfo[] nearRobots, nearEnemies;
    static MapInfo[] nearMapInfo;
    static MapLocation randomTarget;
    static MapLocation closestCheese, lastCheeseSeen;

    static RobotInfo lastSeenCat, closestCat;
    static MapLocation lastRatKingSeen;
    static int catTurn = -Constants.INF, placeTrapTurn = -Constants.INF;

    static int[][] directTiles = new int[60][60], indirectTiles = new int[30][30];

    public Robot(RobotController rc) throws GameActionException {
        this.rc = rc;
        rng = new Random(rc.getID());
        center = new MapLocation(rc.getMapWidth() / 2, rc.getMapHeight() / 2);
        Navigation.initNav(rc, this);
    }

    abstract void play() throws GameActionException;

    void initTurn() throws GameActionException {
        nearRobots = rc.senseNearbyRobots();
        nearEnemies = rc.senseNearbyRobots(-1, Robot.rc.getTeam().opponent());
        closestCat = null;

        MovementManager.update();

        for (int i=nearRobots.length-1; i>=0; i--) {
            if (nearRobots[i].type == UnitType.CAT) {
                if (closestCat == null || myDist(nearRobots[i].location) < myDist(closestCat.location)) {
                    closestCat = nearRobots[i];
                }
            }
        }

        if (closestCat != null) {
            lastSeenCat = closestCat;
            catTurn = rc.getRoundNum();
        }

        nearMapInfo = rc.senseNearbyMapInfos();
        int prevMI = Clock.getBytecodesLeft();
        for (int i=nearMapInfo.length-1; i>=0; i--) {
            MapInfo mi = nearMapInfo[i];
            MapLocation ml = mi.getMapLocation();

            if ((mi.isPassable() ? 1 : -1) != directTiles[ml.x][ml.y]) {
                directTiles[ml.x][ml.y] = mi.isPassable() ? 1 : -1;
                Navigation.BellmanFordNavigator.setPassable(ml, mi.isPassable());
            }

            if (mi.hasCheeseMine()) {
                TargetManager.recordCheeseTower(mi);
            }
        }
        int afterMI = Clock.getBytecodesLeft();
        System.out.println("Bytecode use: " + (prevMI - afterMI));

        TargetManager.updateObjective();
    }

    void endTurn() throws GameActionException {
//        MapLocation randPt = randomPoint();
//        while (directTiles[randPt.x][randPt.y] == 0) {
//            randPt = randomPoint();
//        }

//        getLineOriginatingFrom(randPt);
//        if (linePoint1 != null) {
//            while (!linePoint1.equals(linePoint2)) {
//                rc.setIndicatorDot(linePoint1, 255, 255, 0);
//                linePoint1 = linePoint1.add(linePoint1.directionTo(linePoint2));
//            } rc.setIndicatorDot(linePoint1, 255, 255, 0);
//        }

        // bytecode overflow, certainly, but good visualization
//        int h = rc.getMapHeight();
//        for (int x=0; x<rc.getMapWidth(); x++) {
//            for (int y=0; y<h; y++) {
//                if (directTiles[x][y] != 0)
//                    rc.setIndicatorDot(new MapLocation(x, y),
//                        directTiles[x][y] ==  1 ? 255 : 0,
//                        directTiles[x][y] == -1 ? 255 : 0,
//                        0
//                    );
//            }
//        }

//        Navigation.BellmanFordNavigator.reset(rc.getLocation(), roundTarget);

//        int prev = Clock.getBytecodesLeft();
//        for (int i=1; i<8; i++) {
//            Navigation.BellmanFordNavigator.updateFromPrev(i);
//        }
//        int after = Clock.getBytecodesLeft();
//        System.out.println("Bytecode use: " + (prev - after));
//
//        Navigation.BellmanFordNavigator.drawHistory(7);
//
//        Direction d = Navigation.BellmanFordNavigator.reconstructLastMove(false);
//        if (d != null) {
//            rc.setIndicatorDot(rc.getLocation().add(d), 255, 128, 128);
//        }

//        Navigation.BellmanFordNavigator.resetBlur(rc.getLocation(), roundTarget);
//
//        int prev = Clock.getBytecodesLeft();
//        for (int i=1; i<8; i++) {
//            Navigation.BellmanFordNavigator.updateFromPrevBlur(i);
//        }
//        int after = Clock.getBytecodesLeft();
//        System.out.println("Bytecode use: " + (prev - after));
//
//        Navigation.BellmanFordNavigator.drawBlurHistory(7);
//
//        Direction d = Navigation.BellmanFordNavigator.reconstructLastMove(true);
//        if (d != null) {
//            rc.setIndicatorDot(rc.getLocation().add(d), 255, 128, 128);
//        }

        int dim = (rc.getMapHeight() + rc.getMapWidth()) / 2;
        if (myDist(lastRatKingSeen) >= dim * dim / 4)
            rc.squeak(~0);
    }

    MapLocation linePoint1, linePoint2;
    void getLineOriginatingFrom(MapLocation point) {
        linePoint1 = linePoint2 = null;

        int longest = 0;
        int val = directTiles[point.x][point.y];

        for (int i=0; i<4; i++) {
            Direction d1 = RobotPlayer.directions[i], d2 = RobotPlayer.directions[i+4];
            MapLocation m1 = point, m2 = point;

            while (rc.onTheMap(m1) && directTiles[m1.x][m1.y] == val) m1 = m1.add(d1);
            while (rc.onTheMap(m2) && directTiles[m2.x][m2.y] == val) m2 = m2.add(d2);

            m1 = m1.add(d2);
            m2 = m2.add(d1);

            int dist = Math.max(Math.abs(m1.x - m2.x), Math.abs(m1.y - m2.y));
            if (dist > longest) {
                longest = dist;
                linePoint1 = m1;
                linePoint2 = m2;
            }
        }
    }

    int myDist(MapLocation loc) {
        return rc.getLocation().distanceSquaredTo(loc);
    }
}
