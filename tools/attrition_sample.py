"""Creates demo/src/main/resources/attrition/sample.csv (synthetic data).

    python tools/attrition_sample.py

There is no real employee data behind this. Each person gets a hidden
"disengagement" level. It pushes their ratings, absences, leave and chance of
leaving, each with its own randomness. The file does not use the scoring rules
in AttritionScorer, so the accuracy check is not simply the model agreeing with
itself. People serving notice are left out because that would give the answer
away.
"""
import csv
import math
import pathlib
import random

ROWS = 500
random.seed(2026)


def poisson(mean):
    limit, count, product = math.exp(-mean), 0, random.random()
    while product > limit:
        count += 1
        product *= random.random()
    return count


def rating(disengaged):
    return min(5, max(1, round(random.gauss(3.6 - 0.7 * disengaged, 0.6))))


rows = []
for _ in range(ROWS):
    disengaged = random.gauss(0, 1)
    new_hire = random.random() < 0.12
    tenure = random.randint(5, 89) if new_hire else random.randint(91, 3650)
    ratings = [rating(disengaged) for _ in range(random.randint(0, 1) if new_hire else 3)]
    absences = poisson(math.exp(-0.4 + 0.7 * disengaged))
    leave = poisson(math.exp(0.9 + 0.4 * disengaged))
    odds = -2.2 + 2.0 * disengaged + (0.7 if new_hire else 0)
    left = random.random() < 1 / (1 + math.exp(-odds))
    rows.append([tenure, absences, leave, " ".join(map(str, ratings)), int(left)])

target = pathlib.Path(__file__).parent.parent / "demo/src/main/resources/attrition/sample.csv"
with target.open("w", newline="") as file:
    writer = csv.writer(file, lineterminator="\n")
    writer.writerow(["tenure_days", "absences_30d", "leave_days_90d", "ratings", "left"])
    writer.writerows(rows)
print(f"{len(rows)} rows, {sum(r[-1] for r in rows)} left")
