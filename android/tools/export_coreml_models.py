"""Exports the iOS CoreML tabular models to JSON so the Android app can run them.

TravelRecommender = one-hot encoders + tree-ensemble classifier (softmax).
DurationEstimator  = one-hot encoders + GLM (linear) regressor.
SceneClassifier uses Apple's proprietary VisionFeaturePrint and cannot be exported;
the Android app uses ML Kit image labeling instead.

Usage (needs `pip install coremltools`):
    python export_coreml_models.py <path/to/TripIn/Resources> <path/to/android/app/src/main/assets/ml>
"""
import json
import sys

import coremltools as ct


def one_hot(model):
    enc = model.oneHotEncoder
    return {"input": model.description.input[0].name, "categories": list(enc.stringCategories.vector)}


def vectorizer(model):
    return [{"column": c.inputColumn, "dims": int(c.inputDimensions)} for c in model.featureVectorizer.inputList]


BEHAVIOR = {0: "LTE", 1: "LT", 2: "GTE", 3: "GT", 4: "EQ", 5: "NEQ", 6: "LEAF"}


def export_recommender(src, dst):
    spec = ct.utils.load_spec(f"{src}/TravelRecommender.mlmodel")
    stages = spec.pipelineClassifier.pipeline.models
    encoders = [one_hot(m) for m in stages if m.WhichOneof("Type") == "oneHotEncoder"]
    vec = next(vectorizer(m) for m in stages if m.WhichOneof("Type") == "featureVectorizer")
    tree = next(m.treeEnsembleClassifier for m in stages if m.WhichOneof("Type") == "treeEnsembleClassifier")
    te = tree.treeEnsemble

    trees = {}
    for n in te.nodes:
        node = {"id": int(n.nodeId), "b": BEHAVIOR[n.nodeBehavior]}
        if node["b"] == "LEAF":
            node["v"] = [[int(e.evaluationIndex), float(e.evaluationValue)] for e in n.evaluationInfo]
        else:
            node.update({"f": int(n.branchFeatureIndex), "t": float(n.branchFeatureValue),
                         "yes": int(n.trueChildNodeId), "no": int(n.falseChildNodeId),
                         "missYes": bool(n.missingValueTracksTrueChild)})
        trees.setdefault(int(n.treeId), []).append(node)

    out = {
        "encoders": encoders,
        "vectorizer": vec,
        "classes": list(tree.stringClassLabels.vector),
        "base": list(te.basePredictionValue),
        "transform": "softmax" if tree.postEvaluationTransform == 1 else str(tree.postEvaluationTransform),
        "trees": [sorted(trees[k], key=lambda x: x["id"]) for k in sorted(trees)],
    }
    with open(f"{dst}/travel_recommender.json", "w") as f:
        json.dump(out, f, separators=(",", ":"))


def export_duration(src, dst):
    spec = ct.utils.load_spec(f"{src}/DurationEstimator.mlmodel")
    stages = spec.pipelineRegressor.pipeline.models
    encoders = [one_hot(m) for m in stages if m.WhichOneof("Type") == "oneHotEncoder"]
    vec = next(vectorizer(m) for m in stages if m.WhichOneof("Type") == "featureVectorizer")
    glm = next(m.glmRegressor for m in stages if m.WhichOneof("Type") == "glmRegressor")
    out = {
        "encoders": encoders,
        "vectorizer": vec,
        "weights": list(glm.weights[0].value),
        "offset": float(glm.offset[0]),
    }
    with open(f"{dst}/duration_estimator.json", "w") as f:
        json.dump(out, f, indent=1)


if __name__ == "__main__":
    export_recommender(sys.argv[1], sys.argv[2])
    export_duration(sys.argv[1], sys.argv[2])
    print("exported")
