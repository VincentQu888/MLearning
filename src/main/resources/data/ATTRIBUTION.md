# Iris dataset attribution

The bundled `iris.csv` is an unmodified copy of the Iris data downloaded from:
https://archive.ics.uci.edu/ml/machine-learning-databases/iris/iris.data

Dataset landing page: https://archive.ics.uci.edu/dataset/53/iris

Credit: R. A. Fisher, *Iris*, UCI Machine Learning Repository (1988).
DOI: https://doi.org/10.24432/C56C76

UCI distributes the dataset under Creative Commons Attribution 4.0 International:
https://creativecommons.org/licenses/by/4.0/

The live option retrieves Iris dataset 61, version 1, from OpenML:
https://www.openml.org/d/61
OpenML's API metadata identifies R. A. Fisher as creator, UCI as the original
source, and its licence field as `Public`. Retain the original source credit.
The bundled UCI and live OpenML variants may contain small data differences.

Each record contains four measurements in centimetres (sepal length, sepal
width, petal length, petal width) followed by a species label. There are 150
records, 50 each for setosa, versicolor, and virginica. The application's parser
renames the labels for display; the bundled source file is unchanged.
