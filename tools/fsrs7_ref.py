"""
Independent double-precision reference for FSRS-7 scheduling math.

Transcribed from open-spaced-repetition/fsrs-rs:
  src/model_v7.rs  (forgetting curve, stability/difficulty updates, interval search)
  src/model.rs     (init values, step wrapper)
  src/simulation.rs (S_MIN, S_MAX, D_MIN, D_MAX)

Stdlib only. Run with: python3 -I fsrs7_ref.py > golden.json
"""
import json
import math

W = [
    0.1104, 2.2395, 3.9221, 11.7841, 6.1686, 0.6457, 3.6807, 1.9795, 0.0, 1.3826,
    0.7024, 0.5999, 0.8146, 0.6398, 1.0, 1.3207, 0.6707, 3.8668, 0.4416, 0.0934,
    1.8631, 0.6162, 1.0869, 0.1567, 0.0801, 0.2421, 0.9464, 0.1433, 0.7145, 0.0,
    0.5667, 0.3734, 0.5333, 0.3048,
]
S_MIN = 0.0001
S_MAX = 36500.0
D_MIN = 1.0
D_MAX = 10.0


def clamp(x, lo, hi):
    return min(max(x, lo), hi)


def fast_recall(t, s_fast):
    t = max(t, 0.0)
    s_fast = clamp(s_fast, S_MIN, S_MAX)
    decay1 = -clamp(W[23] * s_fast ** (W[33] - 0.3), 0.01, 0.95)
    factor1 = math.exp(min(math.log(W[25]) / decay1, 60.0)) - 1.0
    return (1.0 + factor1 * (t / s_fast)) ** decay1


def retrievability(t, s, s_fast, d):
    t = max(t, 0.0)
    s = max(s, S_MIN)
    s_fast = max(s_fast, S_MIN)
    d = clamp(d, D_MIN, D_MAX)
    r1 = fast_recall(t, s_fast)
    decay2 = -clamp(W[24], 0.01, 0.95)
    factor2 = W[26] ** (1.0 / decay2) - 1.0
    d_timescale = math.exp((d - 5.0) * (W[32] - 0.3))
    r2 = (1.0 + factor2 * d_timescale * (t / s)) ** decay2
    weight1 = W[27] * s_fast ** (-W[29])
    weight2 = W[28] * s ** W[30] * math.exp((d - 5.0) * (W[31] - 0.5))
    retention = (weight1 * r1 + weight2 * r2) / (weight1 + weight2)
    return retention * (1.0 - 2e-5) + 1e-5


def stability_for_set(start, s, d, r, g):
    hard_penalty = W[start + 6] if g == 2 else 1.0
    easy_bonus = W[start + 7] if g == 4 else 1.0
    new_s_fail = W[start + 3] * ((s + 1.0) ** W[start + 4] - 1.0) * math.exp((1.0 - r) * W[start + 5])
    pls = min(s, new_s_fail)
    sinc = (
        math.exp(W[start] - 1.5)
        * (11.0 - d)
        * s ** (-W[start + 1])
        * (math.exp((1.0 - r) * W[start + 2]) - 1.0)
        * hard_penalty
        * easy_bonus
        + 1.0
    )
    new_s_success = max(pls, s * sinc)
    res = new_s_success if g > 1 else pls
    return clamp(res, S_MIN, S_MAX)


def init_difficulty_raw(g):
    return W[4] - math.exp(W[5] * (g - 1)) + 1.0


def next_difficulty(d, g, retention):
    delta = -W[6] * (g - 3)
    if g == 1:
        delta *= retention + 0.1
    damped = d + (10.0 - d) * delta / 9.0
    return clamp(init_difficulty_raw(4) * 0.01 + damped * 0.99, D_MIN, D_MAX)


def first_review(g):
    s = clamp(W[g - 1], S_MIN, S_MAX)
    return {"s": s, "d": clamp(init_difficulty_raw(g), D_MIN, D_MAX), "sf": clamp(s * 0.8, S_MIN, S_MAX)}


def step(state, dt, g):
    if state is None or state["s"] <= 0.0:
        return first_review(g)
    s = clamp(state["s"], S_MIN, S_MAX)
    d = clamp(state["d"], D_MIN, D_MAX)
    sf = clamp(state["sf"], S_MIN, S_MAX)
    last = {"s": s, "d": d, "sf": sf}
    r = retrievability(dt, s, sf, d)
    new_s = stability_for_set(7, s, d, r, g)
    r_fast = fast_recall(dt, sf)
    new_sf = stability_for_set(15, sf, d, r_fast, g)
    if g == 1:
        new_sf = min(new_sf, new_s * 0.8)
    new_d = next_difficulty(d, g, r)
    return {"s": new_s, "d": new_d, "sf": clamp(new_sf, S_MIN, S_MAX)}


def interval(state, desired_retention):
    dr = clamp(desired_retention, 0.0001, 0.9999)
    if dr >= 0.9999:
        return 0.0
    s = clamp(state["s"], S_MIN, S_MAX)
    sf = clamp(state["sf"], S_MIN, S_MAX)
    d = clamp(state["d"], D_MIN, D_MAX)

    def r_at(t):
        return retrievability(t, s, sf, d)

    low = 0.0
    high = max(s, sf, 1.0)
    while r_at(high) > dr and high < S_MAX:
        high = min(high * 2.0, S_MAX)
    for _ in range(50):
        mid = (low + high) / 2.0
        if r_at(mid) > dr:
            low = mid
        else:
            high = mid
    return clamp((low + high) / 2.0, 0.0, S_MAX)


def rnd(x, n=12):
    return float(f"{x:.{n}g}")


def memory_out(m):
    return {"s": rnd(m["s"]), "d": rnd(m["d"]), "sf": rnd(m["sf"])}


def main():
    out = {}

    # 1. First review per grade.
    out["first_review"] = {str(g): memory_out(first_review(g)) for g in (1, 2, 3, 4)}

    # 2. Retrievability of a fixed state at several times.
    fixed = {"s": 10.0, "d": 5.0, "sf": 8.0}
    out["retrievability_fixed"] = [
        {"t": t, "r": rnd(retrievability(t, fixed["s"], fixed["sf"], fixed["d"]))}
        for t in (0.0, 1.0, 5.0, 10.0, 30.0, 100.0, 365.0)
    ]

    # 3. Desired-retention intervals for the fixed state.
    out["interval_fixed"] = [
        {"dr": dr, "days": rnd(interval(fixed, dr))} for dr in (0.7, 0.8, 0.9, 0.95, 0.99)
    ]

    # 4. Review sequences: (name, grades, elapsed days before each review).
    sequences = [
        ("good_steady", [3, 3, 3, 3, 3, 3], [0, 1, 3, 7, 14, 30]),
        ("hard_then_easy", [2, 4, 2, 4, 3], [0, 2, 4, 9, 20]),
        ("lapse_recovery", [3, 3, 1, 3, 3], [0, 3, 10, 2, 5]),
        ("again_streak", [1, 1, 1, 1], [0, 1, 1, 1]),
        ("easy_long", [4, 4, 4, 4, 4], [0, 5, 20, 60, 180]),
    ]
    out["sequences"] = []
    for name, grades, elapsed in sequences:
        state = None
        steps = []
        for i, (g, dt) in enumerate(zip(grades, elapsed)):
            state = step(state, float(dt), g) if i > 0 else first_review(g)
            steps.append(
                {
                    "grade": g,
                    "elapsed": dt,
                    "memory": memory_out(state),
                    "interval_0_9": rnd(interval(state, 0.9)),
                }
            )
        out["sequences"].append({"name": name, "steps": steps})

    print(json.dumps(out, indent=2))


if __name__ == "__main__":
    main()
