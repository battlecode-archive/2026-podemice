package ZaraLarssonCOPY;

import battlecode.common.Clock;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;

public class ConfidenceSymmetry {
    // actually cursed?
    // determine symmetry based on some confidence score
    // not deterministic probably :)

    static int check = 0, mineCheck = 0;
    static RobotController rc;
    static int numSlots, mapWidth, mapHeight;

    static int confHoriz = 0, confVert = 0, confRot = 0;

    static void init(RobotController rc) {
        ConfidenceSymmetry.rc = rc;
        numSlots = rc.getMapHeight() * rc.getMapWidth();
        mapWidth = rc.getMapWidth();
        mapHeight = rc.getMapHeight();
    }

    static void runConfidenceCheck() {
        MapLocation mine = TargetManager.cheeseTowers[(mineCheck = (mineCheck+1) % TargetManager.CHEESE_BUFFER_SIZE)];
        if (mine != null) {
            if (Robot.directTiles[mapWidth-mine.x-1][mine.y] == -1) confHoriz = -Constants.INF;
            if (Robot.directTiles[mapWidth-1][mapHeight-mine.y-1] == -1) confVert = -Constants.INF;
            if (Robot.directTiles[mapWidth-mine.x-1][mapHeight-mine.y-1] == -1) confRot = -Constants.INF;
        }

        while (Clock.getBytecodesLeft() >= 500 && RobotPlayer.turn == rc.getRoundNum()) {
            int x = check % mapWidth, y = check / mapWidth;
            if (Robot.directTiles[x][y] != 0 && Robot.directTiles[mapWidth-x-1][y] != 0)
                confHoriz += Robot.directTiles[x][y] == Robot.directTiles[mapWidth-x-1][y] ? (Robot.directTiles[x][y] == -1 ? 10 : 1) : -50;

            if (Robot.directTiles[x][y] != 0 && Robot.directTiles[x][mapHeight-y-1] != 0)
                confVert += Robot.directTiles[x][y] == Robot.directTiles[x][mapHeight-y-1] ? (Robot.directTiles[x][y] == -1 ? 10 : 1) : -50;

            if (Robot.directTiles[x][y] != 0 && Robot.directTiles[mapWidth-x-1][mapHeight-y-1] != 0)
                confRot += Robot.directTiles[x][y] == Robot.directTiles[mapWidth-x-1][mapHeight-y-1] ? (Robot.directTiles[x][y] == -1 ? 10 : 1) : -50;

            check = (check + 1) % numSlots;
        }
    }

    static void sprinkleMines() throws GameActionException {
        int pos = (confHoriz >= 0 ? 1 : 0) + (confVert >= 0 ? 1 : 0) + (confRot >= 0 ? 1 : 0);
        int big = (confHoriz > 200 ? 1 : 0) + (confVert > 200 ? 1 : 0) + (confRot > 200 ? 1 : 0);
        if (pos != 1 || big != 1) return;

        MapLocation[] respective = new MapLocation[TargetManager.CHEESE_BUFFER_SIZE];
        if (confHoriz > 100) {
            for (int i = TargetManager.CHEESE_BUFFER_SIZE-1; i>=0; i--) {
                MapLocation tower = TargetManager.cheeseTowers[i];
                if (tower != null)
                    respective[i] = new MapLocation(mapWidth-tower.x-1, tower.y);
            }
        } else if (confVert > 100) {
            for (int i = TargetManager.CHEESE_BUFFER_SIZE-1; i>=0; i--) {
                MapLocation tower = TargetManager.cheeseTowers[i];
                if (tower != null)
                    respective[i] = new MapLocation(tower.x, mapHeight-tower.y-1);
            }
        } else {
            for (int i = TargetManager.CHEESE_BUFFER_SIZE-1; i>=0; i--) {
                MapLocation tower = TargetManager.cheeseTowers[i];
                if (tower != null)
                    respective[i] = new MapLocation(mapWidth-tower.x-1, mapHeight-tower.y-1);
            }
        }

        for (int i = TargetManager.CHEESE_BUFFER_SIZE-1; i>=0 && Clock.getBytecodesLeft() >= 500; i--) {
            if (respective[i] != null)
                Comms.updateKnownMines((respective[i].x << 6) | respective[i].y);
        }
    }
}
