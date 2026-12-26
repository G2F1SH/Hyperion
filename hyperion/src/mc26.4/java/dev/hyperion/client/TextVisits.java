package dev.hyperion.client;

import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import java.util.Optional;

public interface TextVisits extends FormattedText {
    String text();
    Style style();
    static <T> Optional<T> styled(FormattedText text,StyledContentConsumer<T> consumer,Style base){
        return text.visit(consumer,null,base);
    }
    @Override default <T> Optional<T> visitUnbounded(ContentConsumer<T> consumer){
        return consumer.accept(text());
    }
    @Override default <T> Optional<T> visitUnbounded(StyledContentConsumer<T> consumer,Style base){
        return consumer.accept(style().applyTo(base),text());
    }
}
