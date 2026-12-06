package mlearning.usecase.experiment;

import mlearning.usecase.OutputBoundary;
import mlearning.usecase.build.BuildNetwork;
import mlearning.usecase.prepare.PrepareDataset;
import mlearning.usecase.train.TrainNetwork;
import java.util.List;

/** Input boundary for saving and reopening a UC5 experiment configuration. */
public interface ExperimentFiles {
    record SaveInput(String file, TrainNetwork.Input settings) { }
    record Reopened(PrepareDataset.Input selection, PrepareDataset.Output dataset,
                    List<BuildNetwork.LayerData> layers, BuildNetwork.Output network, TrainNetwork.Input settings) { }

    void save(SaveInput input, OutputBoundary<String> presenter);
    void reopen(String file, OutputBoundary<Reopened> presenter);
}
