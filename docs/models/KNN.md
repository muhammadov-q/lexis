# KNN

The model behind `KnnPredictor` in `backend/src/ml/knn_predictor.py`. It reads handwritten digits, not manuscript text. It was our first real model, from before we moved to Greek manuscripts.

OpenCV finds the shapes on the picture that may be digits and turns each one into a 28x28 image, like the MNIST digits. A k-nearest-neighbours classifier then names it.

## Data

[MNIST](https://www.openml.org/d/554) (70,000 handwritten digits), loaded with `fetch_openml`. 33% is kept for the test. The rest is the training set, plus one distorted copy of each image (rotation, scaling, shear, shift and elastic distortion).

## Training

`backend/src/ml/train_knn.py`: scikit-learn's `KNeighborsClassifier` with 6 neighbours weighted by distance, on normalized pixels. The choices behind it are in the notebook [KNN-exploration.ipynb](../../backend/src/ml/notebooks/KNN-exploration.ipynb).

## Results

97.7% accuracy on the 23,100 test digits, as single MNIST images. Finding the digits on a photo is not measured.

## Limits

- It misreads digits when the background is uneven or there is something else on the picture.
- It always answers with a digit, also for letters and stains.
