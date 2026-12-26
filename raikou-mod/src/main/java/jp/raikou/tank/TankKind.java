package jp.raikou.tank;

/** 性能はここを書き換えて調整する。maxSpeed はブロック/tick（1.11 = 約80km/h） */
public enum TankKind {
    MBT("mbt", 2.4F, 300, 1.11F, 2.4F, 3.0F, 30.0F, 1.6),
    BMPT("bmpt", 2.3F, 240, 1.11F, 2.6F, 4.0F, 60.0F, 1.6),
    GAT("gat", 2.7F, 360, 0.70F, 1.6F, 2.0F, 60.0F, 1.95);

    public final String id;
    public final float height, maxHealth, maxSpeed, hullTurn, turretTurn, maxElevation;
    public final double seatY;

    TankKind(String id, float height, float maxHealth, float maxSpeed, float hullTurn,
             float turretTurn, float maxElevation, double seatY) {
        this.id = id;
        this.height = height;
        this.maxHealth = maxHealth;
        this.maxSpeed = maxSpeed;
        this.hullTurn = hullTurn;
        this.turretTurn = turretTurn;
        this.maxElevation = maxElevation;
        this.seatY = seatY;
    }
}
