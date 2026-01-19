package MichaelJackson;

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
    static RobotInfo[] nearRobots;
    static MapInfo[] nearMapInfo;
    static MapLocation randomTarget;
    static MapLocation closestCheese, lastCheeseSeen;

    static RobotInfo lastSeenCat, closestCat, closestSensedEnemy;
    static MapLocation lastRatKingSeen;
    static int catTurn = -Constants.INF, placeTrapTurn = -Constants.INF;

    static int indMaxWidth;
    static int currentSlotMapping;
    static int modBase, totalNumSlots;

    int[] cheeseMines = new int[16];
    Message[] squeaks;

    static int[][] directTiles = new int[60][60], indirectTiles = new int[30][30];
    static boolean[][] selfKnownIndirect = new boolean[30][30];
    static int[] quickGlobalBitmasks = new int[60 * 60 / 4 / 10];
    static boolean[] quickDirty = new boolean[60 * 60 / 4 / 10];

    public Robot(RobotController rc) throws GameActionException {
        Robot.rc = rc;
        rng = new Random(rc.getID());
        center = new MapLocation(rc.getMapWidth() / 2, rc.getMapHeight() / 2);
        Navigation.initNav(rc, this);

        indMaxWidth = Math.ceilDiv(rc.getMapWidth(), 2);
        totalNumSlots = ((rc.getMapWidth()+1)/2) * ((rc.getMapHeight()+1)/2);
        modBase = Math.ceilDiv(
                totalNumSlots,
                10
        ) * 10;
        currentSlotMapping = ((20 * (rc.getRoundNum() - 1)) % modBase);
    }

    abstract void play() throws GameActionException;

    void initTurn() throws GameActionException {
        nearRobots = rc.senseNearbyRobots();
        closestCat = null;
        closestSensedEnemy = null;

        MovementManager.update();

        for (int i=nearRobots.length-1; i>=0; i--) {
            if (nearRobots[i].type == UnitType.CAT) {
                if (closestCat == null || myDist(nearRobots[i].location) < myDist(closestCat.location)) {
                    closestCat = nearRobots[i];
                }
            } else if (nearRobots[i].team.equals(rc.getTeam())) {
                Cache.insertAlly(nearRobots[i]);
            } else {
                Cache.insertEnemy(nearRobots[i]);
                if (closestSensedEnemy == null
                        || myDist(closestSensedEnemy.location) > myDist(nearRobots[i].location)) {
                    closestSensedEnemy = nearRobots[i];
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

                if (!selfKnownIndirect[ml.x / 2][ml.y / 2]) indirectTiles[ml.x / 2][ml.y / 2] = 0;

                indirectTiles[ml.x / 2][ml.y / 2] += mi.isPassable() ? 1 : -1;
                selfKnownIndirect[ml.x / 2][ml.y / 2] = true;

                if (rc.getType() == UnitType.RAT_KING) {
                    int idx = locationToIndex(ml);
                    int mask = 1 << (idx % 10);

                    quickDirty[idx / 10] = true;
                    quickGlobalBitmasks[idx / 10] &= ~mask;
                    if (indirectTiles[ml.x / 2][ml.y / 2] <= 0) quickGlobalBitmasks[idx / 10] |= mask;
                }
            }

            if (mi.hasCheeseMine()) {
                TargetManager.recordCheeseTower(mi.getMapLocation());
            }
        }
        int afterMI = Clock.getBytecodesLeft();
        System.out.println("Bytecode use: " + (prevMI - afterMI));

        TargetManager.updateObjective();
        System.out.println("Updated objective");
    }

    void endTurn() throws GameActionException {
        Cache.clearCache();

        rc.setIndicatorString("" + TargetManager.curObjective);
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

    static int myDist(MapLocation loc) {
        return rc.getLocation().distanceSquaredTo(loc);
    }

    MapLocation indexToLocation(int index) {
        return new MapLocation(index % indMaxWidth * 2, index / indMaxWidth * 2);
    }

    int indexToX(int index) {
        return index % indMaxWidth;
    }

    int indexToY(int index) {
        return index / indMaxWidth;
    }

    int locationToIndex(MapLocation loc) {
        return loc.x / 2 + loc.y / 2 * indMaxWidth;
    }

    int locationToIndex(int x, int y) {
        return x / 2 + y / 2 * indMaxWidth;
    }
}
