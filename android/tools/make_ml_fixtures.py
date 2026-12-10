"""Generates reference predictions straight from the CoreML protobuf specs (independent of
the JSON export) so the Kotlin unit tests can check the Android evaluators match CoreML.

Usage: python make_ml_fixtures.py <TripIn/Resources> <android/app/src/test/resources>
"""
import itertools
import json
import math
import sys

import coremltools as ct


def encode(stages, inputs):
    """One-hot encode string columns, then concatenate per the featureVectorizer."""
    encoded = dict(inputs)
    for m in stages:
        if m.WhichOneof("Type") == "oneHotEncoder":
            name = m.description.input[0].name
            cats = list(m.oneHotEncoder.stringCategories.vector)
            encoded[name] = [1.0 if c == inputs[name] else 0.0 for c in cats]
    vec = []
    fv = next(m for m in stages if m.WhichOneof("Type") == "featureVectorizer").featureVectorizer
    for col in fv.inputList:
        v = encoded[col.inputColumn]
        vec.extend(v if isinstance(v, list) else [float(v)])
    return vec


def tree_predict(te_cls, x):
    te = te_cls.treeEnsemble
    by_tree = {}
    for n in te.nodes:
        by_tree.setdefault(n.treeId, {})[n.nodeId] = n
    scores = list(te.basePredictionValue)
    for tid, nodes in by_tree.items():
        n = nodes[0]
        while n.nodeBehavior != 6:  # LeafNode
            v, t = x[n.branchFeatureIndex], n.branchFeatureValue
            go = {0: v <= t, 1: v < t, 2: v >= t, 3: v > t, 4: v == t, 5: v != t}[n.nodeBehavior]
            n = nodes[n.trueChildNodeId if go else n.falseChildNodeId]
        for e in n.evaluationInfo:
            scores[e.evaluationIndex] += e.evaluationValue
    mx = max(scores)
    exps = [math.exp(s - mx) for s in scores]
    probs = [e / sum(exps) for e in exps]
    labels = list(te_cls.stringClassLabels.vector)
    return labels[max(range(len(probs)), key=lambda i: probs[i])], dict(zip(labels, probs))


def main(src, dst):
    rec = ct.utils.load_spec(f"{src}/TravelRecommender.mlmodel").pipelineClassifier.pipeline.models
    te = rec[-1].treeEnsembleClassifier
    rec_cases = []
    for temp, hum, wind, precip, uv, cond, season, loc in itertools.product(
            [-3.0, 8.5, 18.0, 26.4, 33.0], [35.0, 70.0, 92.0], [1.5, 6.0], [0.0, 45.0, 90.0],
            [1, 5, 9], ["Sunny", "Cloudy", "Rainy", "Snowy"], ["Spring", "Summer", "Autumn", "Winter"],
            ["coastal", "inland", "mountain"]):
        inp = {"Temperature": temp, "Humidity": hum, "WindSpeed": wind, "Precipitation": precip,
               "UVIndex": float(uv), "WeatherType": cond, "Season": season, "Location": loc}
        label, probs = tree_predict(te, encode(rec, inp))
        rec_cases.append({"input": inp, "label": label, "probs": probs})
    rec_cases = rec_cases[::7]  # keep the fixture file small but varied

    dur = ct.utils.load_spec(f"{src}/DurationEstimator.mlmodel").pipelineRegressor.pipeline.models
    glm = dur[-1].glmRegressor
    w, off = list(glm.weights[0].value), glm.offset[0]
    dur_cases = []
    for cat, rating, crowd, pace, wknd, season, size in itertools.product(
            ["beach", "cultural", "indoor", "outdoor", "nature"], [3.2, 4.0, 4.8], [25.0, 75.0],
            ["relaxed", "moderate", "fast"], [0.0, 1.0], ["Spring", "Summer", "Autumn", "Winter"],
            ["small", "medium", "large"]):
        inp = {"attraction_category": cat, "attraction_rating": rating, "crowd_level": crowd,
               "user_pace": pace, "is_weekend": wknd, "season": season, "attraction_size": size}
        x = encode(dur, inp)
        dur_cases.append({"input": inp, "hours": sum(a * b for a, b in zip(w, x)) + off})
    dur_cases = dur_cases[::11]

    with open(f"{dst}/ml_fixtures.json", "w") as f:
        json.dump({"recommender": rec_cases, "duration": dur_cases}, f, indent=0)
    print(len(rec_cases), "recommender cases,", len(dur_cases), "duration cases")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
