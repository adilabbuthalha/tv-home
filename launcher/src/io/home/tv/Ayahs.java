package io.home.tv;

import java.time.LocalDate;

/**
 * One verse (or short run of verses) a day. Arabic is the Uthmani Hafs text and the English is the
 * Abdel Haleem translation, both fetched from the quran.com data via the quran.ai service, not typed
 * from memory. Duas that appear in the Quran, plus a few short reminders.
 */
final class Ayahs {
    private Ayahs() {}

    /** {reference, Arabic, English} */
    static final String[][] ALL = {
        {"2:201", "وَمِنْهُم مَّن يَقُولُ رَبَّنَآ ءَاتِنَا فِى ٱلدُّنْيَا حَسَنَةً وَفِى ٱلْـَٔاخِرَةِ حَسَنَةً وَقِنَا عَذَابَ ٱلنَّارِ",
                "others pray, ‘Our Lord, give us good in this world and in the Hereafter, and protect us from the torment of the Fire.’"},
        {"94:5-6", "فَإِنَّ مَعَ ٱلْعُسْرِ يُسْرًا إِنَّ مَعَ ٱلْعُسْرِ يُسْرًا",
                "So truly where there is hardship there is also ease; truly where there is hardship there is also ease."},
        {"13:28", "ٱلَّذِينَ ءَامَنُوا۟ وَتَطْمَئِنُّ قُلُوبُهُم بِذِكْرِ ٱللَّهِ ۗ أَلَا بِذِكْرِ ٱللَّهِ تَطْمَئِنُّ ٱلْقُلُوبُ",
                "those who have faith and whose hearts find peace in the remembrance of God- truly it is in the remembrance of God that hearts find peace-"},
        {"3:8", "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِن لَّدُنكَ رَحْمَةً ۚ إِنَّكَ أَنتَ ٱلْوَهَّابُ",
                "‘Our Lord, do not let our hearts deviate after You have guided us. Grant us Your mercy: You are the Ever Giving."},
        {"20:25-28", "قَالَ رَبِّ ٱشْرَحْ لِى صَدْرِى وَيَسِّرْ لِىٓ أَمْرِى وَٱحْلُلْ عُقْدَةً مِّن لِّسَانِى يَفْقَهُوا۟ قَوْلِى",
                "Moses said, ‘Lord, lift up my heart and ease my task for me. Untie my tongue, so that they may understand my words,"},
        {"2:152", "فَٱذْكُرُونِىٓ أَذْكُرْكُمْ وَٱشْكُرُوا۟ لِى وَلَا تَكْفُرُونِ",
                "So remember Me; I will remember you. Be thankful to Me, and never ungrateful."},
        {"25:74", "وَٱلَّذِينَ يَقُولُونَ رَبَّنَا هَبْ لَنَا مِنْ أَزْوَٰجِنَا وَذُرِّيَّـٰتِنَا قُرَّةَ أَعْيُنٍ وَٱجْعَلْنَا لِلْمُتَّقِينَ إِمَامًا",
                "those who pray, ‘Our Lord, give us joy in our spouses and offspring. Make us good examples to those who are aware of You’."},
        {"17:24", "وَٱخْفِضْ لَهُمَا جَنَاحَ ٱلذُّلِّ مِنَ ٱلرَّحْمَةِ وَقُل رَّبِّ ٱرْحَمْهُمَا كَمَا رَبَّيَانِى صَغِيرًا",
                "and lower your wing in humility towards them in kindness and say, ‘Lord, have mercy on them, just as they cared for me when I was little.’"},
        {"93:3-5", "مَا وَدَّعَكَ رَبُّكَ وَمَا قَلَىٰ وَلَلْـَٔاخِرَةُ خَيْرٌ لَّكَ مِنَ ٱلْأُولَىٰ وَلَسَوْفَ يُعْطِيكَ رَبُّكَ فَتَرْضَىٰٓ",
                "your Lord has not forsaken you [Prophet], nor does He hate you, and the future will be better for you than the past; your Lord is sure to give you so much that you will be well satisfied."},
        {"20:114", "فَتَعَـٰلَى ٱللَّهُ ٱلْمَلِكُ ٱلْحَقُّ ۗ وَلَا تَعْجَلْ بِٱلْقُرْءَانِ مِن قَبْلِ أَن يُقْضَىٰٓ إِلَيْكَ وَحْيُهُۥ ۖ وَقُل رَّبِّ زِدْنِى عِلْمًا",
                "exalted be God, the one who is truly in control. [Prophet], do not rush to recite before the revelation is fully complete but say, ‘Lord, increase me in knowledge!’"},
        {"21:87", "وَذَا ٱلنُّونِ إِذ ذَّهَبَ مُغَـٰضِبًا فَظَنَّ أَن لَّن نَّقْدِرَ عَلَيْهِ فَنَادَىٰ فِى ٱلظُّلُمَـٰتِ أَن لَّآ إِلَـٰهَ إِلَّآ أَنتَ سُبْحَـٰنَكَ إِنِّى كُنتُ مِنَ ٱلظَّـٰلِمِينَ",
                "And remember the man with the whale,when he went off angrily, thinking We could not restrict him, but then he cried out in the deep darkness, ‘There is no God but You, glory be to You, I was wrong.’"},
        {"9:129", "فَإِن تَوَلَّوْا۟ فَقُلْ حَسْبِىَ ٱللَّهُ لَآ إِلَـٰهَ إِلَّا هُوَ ۖ عَلَيْهِ تَوَكَّلْتُ ۖ وَهُوَ رَبُّ ٱلْعَرْشِ ٱلْعَظِيمِ",
                "If they turn away, [Prophet], say ,‘God is enough for me: there is no god but Him; I put my trust in Him; He is the Lord of the Mighty Throne.’"},
        {"14:40", "رَبِّ ٱجْعَلْنِى مُقِيمَ ٱلصَّلَوٰةِ وَمِن ذُرِّيَّتِى ۚ رَبَّنَا وَتَقَبَّلْ دُعَآءِ",
                "Lord, grant that I and my offspring may keep up the prayer. Our Lord, accept my request."},
        {"112:1-4", "قُلْ هُوَ ٱللَّهُ أَحَدٌ ٱللَّهُ ٱلصَّمَدُ لَمْ يَلِدْ وَلَمْ يُولَدْ وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ",
                "Say, ‘He is God the One, God the eternal. He begot no one nor was He begotten. No one is comparable to Him.’"},
        {"18:10", "إِذْ أَوَى ٱلْفِتْيَةُ إِلَى ٱلْكَهْفِ فَقَالُوا۟ رَبَّنَآ ءَاتِنَا مِن لَّدُنكَ رَحْمَةً وَهَيِّئْ لَنَا مِنْ أَمْرِنَا رَشَدًا",
                "When the young men sought refuge in the cave and said, ‘Our Lord, grant us Your mercy, and find us a good way out of our ordeal,’"},
        {"7:23", "قَالَا رَبَّنَا ظَلَمْنَآ أَنفُسَنَا وَإِن لَّمْ تَغْفِرْ لَنَا وَتَرْحَمْنَا لَنَكُونَنَّ مِنَ ٱلْخَـٰسِرِينَ",
                "They replied, ‘Our Lord, we have wronged our souls: if You do not forgive us and have mercy, we shall be lost.’"},
        {"23:118", "وَقُل رَّبِّ ٱغْفِرْ وَٱرْحَمْ وَأَنتَ خَيْرُ ٱلرَّٰحِمِينَ",
                "Say [Prophet], ‘Lord, forgive and have mercy: You are the most merciful of all.’"},
        {"21:107", "وَمَآ أَرْسَلْنَـٰكَ إِلَّا رَحْمَةً لِّلْعَـٰلَمِينَ",
                "It was only as a mercy that We sent you [Prophet] to all people."},
        {"2:127", "وَإِذْ يَرْفَعُ إِبْرَٰهِـۧمُ ٱلْقَوَاعِدَ مِنَ ٱلْبَيْتِ وَإِسْمَـٰعِيلُ رَبَّنَا تَقَبَّلْ مِنَّآ ۖ إِنَّكَ أَنتَ ٱلسَّمِيعُ ٱلْعَلِيمُ",
                "As Abraham and Ishmael built up the foundations of the House [they prayed], ‘Our Lord, accept [this] from us. You are the All Hearing, the All Knowing."},
        {"28:24", "فَسَقَىٰ لَهُمَا ثُمَّ تَوَلَّىٰٓ إِلَى ٱلظِّلِّ فَقَالَ رَبِّ إِنِّى لِمَآ أَنزَلْتَ إِلَىَّ مِنْ خَيْرٍ فَقِيرٌ",
                "He watered their flocks for them, withdrew into the shade, and prayed, ‘My Lord, I am in dire need of whatever good thing You may send me,’"},
        {"71:28", "رَّبِّ ٱغْفِرْ لِى وَلِوَٰلِدَىَّ وَلِمَن دَخَلَ بَيْتِىَ مُؤْمِنًا وَلِلْمُؤْمِنِينَ وَٱلْمُؤْمِنَـٰتِ وَلَا تَزِدِ ٱلظَّـٰلِمِينَ إِلَّا تَبَارًۢا",
                "Lord, forgive me, my parents, and whoever enters my house as a believer. Forgive believing men and women but bring nothing but ruin down on the evildoers!’"},
        {"21:83", "۞ وَأَيُّوبَ إِذْ نَادَىٰ رَبَّهُۥٓ أَنِّى مَسَّنِىَ ٱلضُّرُّ وَأَنتَ أَرْحَمُ ٱلرَّٰحِمِينَ",
                "Remember Job, when he cried to his Lord, ‘Suffering has truly afflicted me, but you are the Most Merciful of the merciful.’"},
    };

    /** The verse for this day: the same all day, then the next one tomorrow. */
    static String[] forDay(LocalDate d) {
        return ALL[(int) Math.floorMod(d.toEpochDay(), (long) ALL.length)];
    }
}
