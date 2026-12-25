package com.scrollbuddy.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.scrollbuddy.app.R;
import com.scrollbuddy.app.data.DailyCount;
import com.scrollbuddy.app.databinding.ItemHistoryDayBinding;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public class HistoryAdapter extends ListAdapter<DailyCount, HistoryAdapter.ViewHolder> {

    private static final DateTimeFormatter SHORT_DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d", Locale.getDefault());
    private static final DateTimeFormatter FULL_DAY_FORMAT =
            DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault());

    private static final DiffUtil.ItemCallback<DailyCount> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<DailyCount>() {
                @Override
                public boolean areItemsTheSame(@NonNull DailyCount oldItem, @NonNull DailyCount newItem) {
                    return oldItem.date.equals(newItem.date);
                }

                @Override
                public boolean areContentsTheSame(@NonNull DailyCount oldItem, @NonNull DailyCount newItem) {
                    return oldItem.date.equals(newItem.date)
                            && oldItem.instagramCount == newItem.instagramCount
                            && oldItem.youtubeCount == newItem.youtubeCount;
                }
            };

    public HistoryAdapter() {
        super(DIFF_CALLBACK);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemHistoryDayBinding binding = ItemHistoryDayBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemHistoryDayBinding binding;

        ViewHolder(ItemHistoryDayBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(DailyCount item) {
            Context context = binding.getRoot().getContext();
            binding.tvItemDate.setText(formatDisplayDate(context, item.date));
            binding.tvItemReels.setText(
                    context.getString(R.string.history_reels_format, item.instagramCount));
            binding.tvItemShorts.setText(
                    context.getString(R.string.history_shorts_format, item.youtubeCount));
            binding.tvItemTotal.setText(String.valueOf(item.getTotalCount()));
            com.scrollbuddy.app.utils.PrefsHelper prefs = new com.scrollbuddy.app.utils.PrefsHelper(context);
            binding.tvItemMeta.setText(com.scrollbuddy.app.utils.PrefsHelper.formatWatchDuration(
                    prefs.getWatchSeconds(item.date)) + " · "
                    + (item.getTotalCount() < prefs.getDailyLimitForDate(item.date) ? "Under limit" : "Limit reached"));

            int ig = Math.max(0, item.instagramCount);
            int yt = Math.max(0, item.youtubeCount);
            LinearLayout.LayoutParams igParams =
                    (LinearLayout.LayoutParams) binding.barReelsRatio.getLayoutParams();
            LinearLayout.LayoutParams ytParams =
                    (LinearLayout.LayoutParams) binding.barShortsRatio.getLayoutParams();
            if (ig == 0 && yt == 0) {
                igParams.weight = 0f;
                ytParams.weight = 0f;
            } else {
                igParams.weight = ig;
                ytParams.weight = yt;
            }
            binding.barReelsRatio.setLayoutParams(igParams);
            binding.barShortsRatio.setLayoutParams(ytParams);
        }

        private String formatDisplayDate(Context context, String isoDate) {
            try {
                LocalDate parsed = LocalDate.parse(isoDate);
                LocalDate today = LocalDate.now();
                if (parsed.equals(today)) {
                    return context.getString(R.string.history_today) + " · " + parsed.format(SHORT_DATE_FORMAT);
                } else if (parsed.equals(today.minusDays(1))) {
                    return context.getString(R.string.history_yesterday) + " · " + parsed.format(SHORT_DATE_FORMAT);
                } else {
                    return parsed.format(FULL_DAY_FORMAT);
                }
            } catch (DateTimeParseException e) {
                return isoDate;
            }
        }
    }
}
