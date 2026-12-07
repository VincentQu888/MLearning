package mlearning.use_case.experiment;

import java.util.List;

import mlearning.use_case.OutputBoundary;
import mlearning.use_case.build.BuildNetwork;
import mlearning.use_case.prepare.PrepareDataset;
import mlearning.use_case.train.TrainNetwork;

/** Input boundary for saving and reopening a UC5 experiment configuration. */
public interface ExperimentFiles {
    /**
     * Saves the applied experiment with the current training settings.
     *
     * @param input destination and training settings
     * @param presenter receiver for the save confirmation or error
     */
    void save(SaveInput input, OutputBoundary<String> presenter);

    /**
     * Restores a validated configuration without a trained model.
     *
     * @param file saved experiment path
     * @param presenter receiver for the restored configuration or error
     */
    void reopen(String file, OutputBoundary<Reopened> presenter);

    record SaveInput(String file, TrainNetwork.Input settings) {
    }

    record Reopened(
            PrepareDataset.Input selection,
            PrepareDataset.Output dataset,
            List<BuildNetwork.LayerData> layers,
            BuildNetwork.Output network,
            TrainNetwork.Input settings) {
    }
}
