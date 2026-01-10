package ABBA;

import battlecode.common.*;
import battlecode.server.GameInfo;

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

    Random rng;
    MapLocation center;

    MapLocation roundTarget;
    RobotInfo[] nearRobots;
    MapInfo[] nearMapInfo;

    RobotInfo lastSeenCat;
    int catTurn = 0;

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
        RobotInfo closestCat = null;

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
    }

    void endTurn() throws GameActionException {
        nearMapInfo = rc.senseNearbyMapInfos();
        int prevMI = Clock.getBytecodesLeft();
        for (int i=nearMapInfo.length-1; i>=0; i--) {
            MapInfo mi = nearMapInfo[i];
            MapLocation ml = mi.getMapLocation();

            if ((mi.isPassable() ? 1 : -1) != directTiles[ml.x][ml.y]) {
                directTiles[ml.x][ml.y] = mi.isPassable() ? 1 : -1;
                Navigation.BellmanFordNavigator.setPassable(ml, mi.isPassable());
            }
        }
        int afterMI = Clock.getBytecodesLeft();
        System.out.println("Bytecode use: " + (prevMI - afterMI));

        MapLocation randPt = randomPoint();
        while (directTiles[randPt.x][randPt.y] == 0) {
            randPt = randomPoint();
        }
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

    int encodePosition(MapLocation loc) {
        return (loc.x / 2) | ((loc.y / 2) << 5);
    }

    MapLocation decodePosition(int loc) {
        return new MapLocation((loc & 0x1f) * 2, (loc >> 5) * 2);
    }

    MapLocation randomPoint() {
        return new MapLocation(rng.nextInt(0, rc.getMapWidth()), rng.nextInt(0, rc.getMapHeight()));
    }
}
