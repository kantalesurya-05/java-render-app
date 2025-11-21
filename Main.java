import java.util.*;
import java.text.DecimalFormat;

/**
 * Fireflow - Terminal Edition (12-category input)
 * Single-file Java console app (no DB).
 *
 * Prompts user for fixed expense categories and runs FIRE calculations.
 */
public class Fireflow {
    static final Scanner sc = new Scanner(System.in);
    static final DecimalFormat df = new DecimalFormat("#,##0.00");

    enum Risk { LOW, MODERATE, HIGH }
    enum FireStyle { LEAN, REGULAR, FAT, COAST, BARISTA, AGGRESSIVE }
    enum HouseStatus { NONE, OWN, BUYING }

    public static void main(String[] args){
        greet();
        String name = inputString("Enter your name (or press Enter to skip): ");
        int age = inputInt("Enter your age (years): ", 15, 100);
        HouseStatus house = chooseHouse();
        double monthlyIncome = inputDouble("Monthly net income (₹): ", 0, Double.MAX_VALUE);
        double currentSavings = inputDouble("Current total savings (₹): ", 0, Double.MAX_VALUE);

        // Predefined 12 categories
        String[] categories = new String[]{
            "Rent / Housing",
            "Food & Groceries",
            "Utilities (Water/Electricity/Gas)",
            "Transport",
            "Phone & Internet (SIM + WiFi)",
            "Insurance (Health/Life)",
            "Loan EMI",
            "Education / Fees",
            "Subscriptions (OTT, apps)",
            "Shopping / Lifestyle",
            "Eating Out (takeaway/dining)",
            "Entertainment / Others"
        };

        // Which categories should ask essential check
        boolean[] needsEssentialCheck = new boolean[]{
            false, // Rent
            false, // Food
            false, // Utilities
            false, // Transport
            false, // Phone/Internet
            false, // Insurance
            false, // Loan EMI
            false, // Education
            true,  // Subscriptions
            true,  // Shopping
            true,  // Eating Out
            true   // Entertainment / Others
        };

        System.out.println("\nEnter monthly amounts for common categories (enter 0 if none).");

        double essentialTotal = 0.0;
        double nonEssentialTotal = 0.0;
        Map<String, Double> categoryAmounts = new LinkedHashMap<>();

        for(int i=0; i<categories.length; i++){
            String cat = categories[i];
            double amt = inputDouble("  " + cat + " (₹): ", 0, Double.MAX_VALUE);
            categoryAmounts.put(cat, amt);

            if(amt == 0) continue;

            boolean isEssential = true;
            if(needsEssentialCheck[i]){
                // Ask only for optional categories
                isEssential = yesNo("    Mark AS ESSENTIAL? (y/n)  [type n if non-essential]: ");
            }

            if(isEssential) essentialTotal += amt;
            else nonEssentialTotal += amt;
        }

        double totalExpenses = essentialTotal + nonEssentialTotal;
        System.out.println("\nSummary: Monthly expenses = ₹" + df.format(totalExpenses));
        System.out.println("  Essential = ₹" + df.format(essentialTotal));
        System.out.println("  Non-essential = ₹" + df.format(nonEssentialTotal));

        // Risk & lifestyle quiz
        System.out.println("\nShort risk & lifestyle quiz (helps determine recommended allocation).");
        Risk risk = runQuiz();

        // Suggest FIRE style and let user override
        FireStyle suggestedFire = suggestFireStyle(age, totalExpenses, risk);
        System.out.println("\nSuggested FIRE style: " + suggestedFire);
        System.out.println("Styles: LEAN, REGULAR, FAT, COAST, BARISTA, AGGRESSIVE");
        String chosen = inputString("Enter FIRE style to use (press Enter to accept suggestion): ");
        FireStyle fireStyle = chosen.trim().isEmpty() ? suggestedFire : parseFireStyle(chosen.trim());

        // Financial parameters
        double inflationPct = inputDouble("Expected annual inflation % (suggest 4): ", 0, 100) / 100.0;
        double expectedReturnPct = inputDouble("Expected annual return % (suggest 6 for moderate): ", -10, 200) / 100.0;
        int multiplier = defaultMultiplierFor(fireStyle);

        System.out.println("\nUsing FIRE multiplier: " + multiplier + "× annual expenses.");
        if(yesNo("Change multiplier? (y/n): ")){
            multiplier = inputInt("Enter new multiplier (e.g. 20-35): ", 1, 100);
        }

        // Compute
        double monthlySavings = monthlyIncome - totalExpenses;
        double annualSavings = Math.max(0.0, monthlySavings * 12.0);
        double annualExpenses = totalExpenses * 12.0;
        double fireNumber = annualExpenses * multiplier;
        int yearsToFire = yearsToFireIterative(currentSavings, annualSavings, expectedReturnPct, fireNumber);
        int retireAge = (yearsToFire==999) ? -1 : age + yearsToFire;
        double presentEquiv = inflationAdjustedPresentValue(fireNumber, inflationPct, (yearsToFire==999?30:yearsToFire));

        // Output summary
        System.out.println("\n----- RESULTS -----");
        System.out.println("Monthly income: ₹" + df.format(monthlyIncome));
        System.out.println("Monthly expenses: ₹" + df.format(totalExpenses));
        System.out.println("  Essential total: ₹" + df.format(essentialTotal));
        System.out.println("  Non-essential total: ₹" + df.format(nonEssentialTotal));
        System.out.println("Monthly savings: ₹" + df.format(monthlySavings));
        System.out.println("Annual savings: ₹" + df.format(annualSavings));
        System.out.println("FIRE target (corpus): ₹" + df.format(fireNumber) + " (" + multiplier + "× annual expense)");
        System.out.println("Estimated years to FIRE (with return " + (expectedReturnPct*100) + "%): " + (yearsToFire==999? "practically never" : yearsToFire));
        System.out.println("Estimated retirement age: " + (retireAge==-1? "N/A" : retireAge));
        System.out.println("Present-equivalent of FIRE corpus (inflation " + (inflationPct*100) + "%): ₹" + df.format(presentEquiv));

        // Allocation suggestion
        System.out.println("\n--- Suggested allocation of monthly savings ---");
        Map<String, Double> alloc = allocate(monthlySavings, risk, age);
        for(Map.Entry<String, Double> e : alloc.entrySet()){
            double val = e.getValue();
            double pct = monthlySavings>0 ? (val / monthlySavings * 100.0) : 0.0;
            System.out.println(String.format("  %-12s : ₹%10s  (%.1f%%)", e.getKey(), df.format(val), pct));
        }

        // Emergency fund guidance
        int recommendedMonths = 3;
        System.out.println("\nEmergency fund guidance:");
        System.out.println("  If you have no dedicated emergency fund, aim for 3-6 months of essential expenses.");
        System.out.println("  Essential monthly spend (approx): ₹" + df.format(essentialTotal));
        System.out.println("  Recommended emergency fund (3 months): ₹" + df.format(essentialTotal * recommendedMonths));

        // Non-essential suggestions (simple)
        System.out.println("\n--- Non-essential spending analysis ---");
        System.out.println("Total non-essential per month: ₹" + df.format(nonEssentialTotal));
        if(nonEssentialTotal <= 0){
            System.out.println("No non-essential spend recorded (or you entered 0).");
        } else {
            double cut = nonEssentialTotal * 0.5; // suggest 50% cut
            System.out.println("Suggestion: Cut non-essential by 50% → save ₹" + df.format(cut) + " per month.");
            double newMonthlySavings = monthlySavings + cut;
            double newAnnualSavings = Math.max(0.0, newMonthlySavings * 12);
            int newYears = yearsToFireIterative(currentSavings, newAnnualSavings, expectedReturnPct, fireNumber);
            if(yearsToFire==999 && newYears==999){
                System.out.println("Even with cuts, the plan can't reach FIRE with current parameters. Increase savings or expected return.");
            } else {
                String newYearsStr = (newYears==999) ? "practically never" : String.valueOf(newYears);
                int delta = (yearsToFire==999 || newYears==999) ? 0 : yearsToFire - newYears;
                System.out.println("  New monthly savings: ₹" + df.format(newMonthlySavings));
                System.out.println("  New estimated years to FIRE: " + newYearsStr + (delta>0 ? "  (faster by " + delta + " years)" : ""));
            }
        }

        // Category breakdown
        System.out.println("\nCategory breakdown (monthly):");
        for(Map.Entry<String, Double> e : categoryAmounts.entrySet()){
            System.out.println(String.format("  %-25s : ₹%10s", e.getKey(), df.format(e.getValue())));
        }

        // Quick simulator loop
        while(true){
            System.out.println("\nSimulator options: (1) tweak monthly savings  (2) tweak inflation  (3) tweak return  (4) quit");
            int s = inputInt("Choose option [1-4]: ", 1, 4);
            if(s==4) break;
            if(s==1){
                double newMonthlySavings = inputDouble("Enter new monthly savings (₹): ", -1e9, 1e9);
                double newAnnual = Math.max(0.0, newMonthlySavings * 12);
                int y = yearsToFireIterative(currentSavings, newAnnual, expectedReturnPct, fireNumber);
                System.out.println("  Years to FIRE: " + (y==999? "practically never" : y) + " (retire age " + (y==999? "N/A" : (age+y)) + ")");
            } else if(s==2){
                double newInfl = inputDouble("New inflation % (e.g. 5): ", -50, 100) / 100.0;
                double pres = inflationAdjustedPresentValue(fireNumber, newInfl, (yearsToFire==999?30:yearsToFire));
                System.out.println("  Present equivalent of FIRE corpus with new inflation: ₹" + df.format(pres));
            } else if(s==3){
                double newReturn = inputDouble("New expected return % (e.g. 7): ", -50, 200) / 100.0;
                int y = yearsToFireIterative(currentSavings, annualSavings, newReturn, fireNumber);
                System.out.println("  Years to FIRE with return " + (newReturn*100) + "%: " + (y==999? "practically never" : y));
            }
        }

        System.out.println("\nDone. Copy results from terminal or take screenshots for submission. Go make this pretty later.");
    }

    // ------------------ Utilities ------------------

    static void greet(){
        System.out.println("FIREFlow — Terminal Edition (12-category input)");
        System.out.println("A simple expense + FIRE planner you can run locally. No DB, no cloud.");
        System.out.println("---------------------------------------------------------------\n");
    }

    static String inputString(String prompt){
        System.out.print(prompt);
        String s = sc.nextLine();
        return s==null? "": s.trim();
    }

    static int inputInt(String prompt, int min, int max){
        while(true){
            System.out.print(prompt);
            String ln = sc.nextLine().trim();
            try{
                int v = Integer.parseInt(ln);
                if(v < min || v > max) {
                    System.out.println("  Value must be between " + min + " and " + max);
                    continue;
                }
                return v;
            } catch(Exception ex){
                System.out.println("  Please enter an integer.");
            }
        }
    }

    static double inputDouble(String prompt, double min, double max){
        while(true){
            System.out.print(prompt);
            String ln = sc.nextLine().trim();
            try{
                double v = Double.parseDouble(ln);
                if(v < min || v > max){
                    System.out.println("  Value must be between " + min + " and " + max);
                    continue;
                }
                return v;
            } catch(Exception ex){
                System.out.println("  Please enter a number (e.g. 12345 or 12345.67).");
            }
        }
    }

    static boolean yesNo(String prompt){
        while(true){
            System.out.print(prompt);
            String ln = sc.nextLine().trim().toLowerCase();
            if(ln.equals("y") || ln.equals("yes")) return true;
            if(ln.equals("n") || ln.equals("no")) return false;
            System.out.println("  Please type y or n.");
        }
    }

    static HouseStatus chooseHouse(){
        System.out.println("Do you already own a house?");
        System.out.println("  1) No");
        System.out.println("  2) Yes, I own it");
        System.out.println("  3) No, planning to buy");
        int c = inputInt("Choose [1-3]: ", 1, 3);
        if(c==1) return HouseStatus.NONE;
        if(c==2) return HouseStatus.OWN;
        return HouseStatus.BUYING;
    }

    // Quiz
    static Risk runQuiz(){
        int score = 0;
        System.out.println("Q1) If your investments dropped 20% in a year, you'd:");
        System.out.println("  1) Panic and sell");
        System.out.println("  2) Hold and reassess");
        System.out.println("  3) Buy more (opportunity)");
        int a = inputInt("Answer [1-3]: ",1,3);
        if(a==1) score += 0; else if(a==2) score += 1; else score += 2;

        System.out.println("Q2) Investment horizon for most of this money:");
        System.out.println("  1) <3 years");
        System.out.println("  2) 3-10 years");
        System.out.println("  3) >10 years");
        a = inputInt("Answer [1-3]: ",1,3);
        if(a==1) score += 0; else if(a==2) score += 1; else score += 2;

        System.out.println("Q3) Which matters most?");
        System.out.println("  1) Capital preservation");
        System.out.println("  2) Balance safety + growth");
        System.out.println("  3) Aggressive growth");
        a = inputInt("Answer [1-3]: ",1,3);
        if(a==1) score +=0; else if(a==2) score +=1; else score+=2;

        System.out.println("Q4) How comfortable are you with living frugally to retire early?");
        System.out.println("  1) Not at all");
        System.out.println("  2) Somewhat");
        System.out.println("  3) Very comfortable");
        a = inputInt("Answer [1-3]: ",1,3);
        if(a==1) score +=0; else if(a==2) score +=1; else score+=2;

        if(score <= 3) {
            System.out.println("Quiz result: Risk = LOW");
            return Risk.LOW;
        } else if(score <=6){
            System.out.println("Quiz result: Risk = MODERATE");
            return Risk.MODERATE;
        } else {
            System.out.println("Quiz result: Risk = HIGH");
            return Risk.HIGH;
        }
    }

    static FireStyle suggestFireStyle(int age, double monthlyExpenses, Risk r){
        if(r==Risk.HIGH && age < 40) return FireStyle.AGGRESSIVE;
        if(r==Risk.MODERATE && monthlyExpenses < 20000) return FireStyle.LEAN;
        if(r==Risk.LOW && monthlyExpenses > 40000) return FireStyle.FAT;
        if(age > 45 && r!=Risk.HIGH) return FireStyle.COAST;
        return FireStyle.REGULAR;
    }

    static FireStyle parseFireStyle(String s){
        try {
            return FireStyle.valueOf(s.trim().toUpperCase());
        } catch(Exception ex){
            System.out.println("Unknown style, defaulting to REGULAR.");
            return FireStyle.REGULAR;
        }
    }

    static int defaultMultiplierFor(FireStyle fs){
        switch(fs){
            case LEAN: return 20;
            case REGULAR: return 25;
            case FAT: return 30;
            case COAST: return 20;
            case BARISTA: return 15;
            case AGGRESSIVE: return 18;
            default: return 25;
        }
    }

    // iterative years to FIRE
    static int yearsToFireIterative(double currentSavings, double annualSavings, double expectedReturn, double fireTarget){
        if(annualSavings <= 0 && expectedReturn <= 0){
            return currentSavings >= fireTarget ? 0 : 999;
        }
        double s = currentSavings;
        int years = 0;
        while(s < fireTarget && years <= 200){
            s = s * (1 + expectedReturn) + annualSavings;
            years++;
        }
        if(years > 199) return 999;
        return years;
    }

    static double inflationAdjustedPresentValue(double futureValue, double inflationRate, int years){
        return futureValue / Math.pow(1 + inflationRate, Math.max(0, years));
    }

    // Allocation strategy
    static Map<String, Double> allocate(double monthlySavings, Risk risk, int age){
        Map<String, Double> out = new LinkedHashMap<>();
        double total = Math.max(0.0, monthlySavings);
        double e=0.25, s=0.25, l=0.25, r=0.15, h=0.10; // default
        if(risk==Risk.LOW){ e=0.4; s=0.2; l=0.25; r=0.1; h=0.05; }
        if(risk==Risk.MODERATE){ e=0.25; s=0.3; l=0.25; r=0.15; h=0.05; }
        if(risk==Risk.HIGH){ e=0.15; s=0.2; l=0.2; r=0.15; h=0.3; }

        if(age > 50){
            double shift = Math.min(h, 0.1);
            h -= shift;
            r += shift;
        }

        out.put("Emergency", total * e);
        out.put("ShortTerm", total * s);
        out.put("LongTerm", total * l);
        out.put("Retirement", total * r);
        out.put("HighGrowth", total * h);
        return out;
    }
}
